package com.efjlink.core.position;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.cot.CotInfo;
import com.efjlink.core.cot.PliBuilder;
import com.efjlink.core.framing.FramingMode;
import com.efjlink.core.link.LinkStats;
import com.efjlink.core.link.ManualScheduler;
import com.efjlink.core.link.RadioLink;
import com.efjlink.core.radio.RadioTransport;
import com.efjlink.core.sim.SimulatedChannel;
import com.efjlink.core.sim.SyntheticNmea;
import com.efjlink.core.sim.SyntheticPeers;
import com.efjlink.core.wire.Envelope;

import org.junit.Before;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** A radio's own GPS position, from serial bytes to the CoT marker. Everything here is fabricated. */
public class RadioGpsLinkTest implements RadioLink.Listener {

    private final List<String> xml = new ArrayList<>();
    private final List<CotInfo> info = new ArrayList<>();
    private ManualScheduler clock;

    @Override
    public void onCotReceived(String x, CotInfo i) {
        xml.add(x);
        info.add(i);
    }

    @Override
    public void onTransportState(RadioTransport.State state, String detail) {
        // Not under test here.
    }

    @Before
    public void setUp() {
        clock = new ManualScheduler(1_000_000);
    }

    private RadioLink link(LinkSettings s) {
        final RadioLink l = new RadioLink(new SimulatedChannel(clock, new Random(1), 960, 0, 0).newRadio("ME"),
                s, clock, new Random(2), "ME", this);
        l.open();
        return l;
    }

    private static void feed(RadioLink l, byte[] b) {
        // One byte at a time: the port gives no guarantee about chunk sizes.
        for (int i = 0; i < b.length; i++) {
            l.onBytes(b, i, 1);
        }
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }

    @Test
    public void plainTextOnTheSerialPortBecomesAMarker() {
        final RadioLink l = link(LinkSettings.defaults());
        feed(l, ascii("\r\n" + SyntheticNmea.rmc("7001234", 10.5, -20.25, 3_600_000)));
        assertEquals(1, xml.size());
        assertEquals("efjlink-p25-7001234", info.get(0).uid);
        assertEquals("a-f-G-U-C", info.get(0).type);
        assertTrue(xml.get(0), xml.get(0).contains("lat=\"10.500000\" lon=\"-20.250000\""));
        assertTrue(xml.get(0).contains("callsign=\"P25 7001234\""));
        assertEquals(1, l.stats().radioPositions);
        assertEquals(0, l.stats().receiveErrors);
    }

    @Test
    public void framedTextWorksInBothFramingsAndIsNotAnError() {
        for (FramingMode m : FramingMode.values()) {
            xml.clear();
            final RadioLink l = link(LinkSettings.builder().framing(m).build());
            feed(l, m.codec(1024).encode(ascii(SyntheticNmea.rmc("A1", 10.5, 20.25, 0).trim())));
            assertEquals(m.title(), 1, xml.size());
            assertEquals(m.title(), 0, l.stats().receiveErrors);
        }
    }

    @Test
    public void gpsTextBetweenCotFramesDisturbsNeither() {
        for (FramingMode m : FramingMode.values()) {
            xml.clear();
            info.clear();
            final RadioLink l = link(LinkSettings.builder().framing(m).build());
            for (int i = 0; i < 3; i++) {
                final String pli = new PliBuilder().uid("unit-" + i).callsign("U" + i).point(10, 20).time(i).build();
                feed(l, m.codec(1024).encode(Envelope.wrap(pli, true)));
                feed(l, ascii(SyntheticNmea.rmc("R" + i, 10.5, 20.25, i * 1000L)));
            }
            assertEquals(m.title(), 6, xml.size());
            assertEquals(m.title(), "efjlink-p25-R2", info.get(5).uid);
            assertEquals(m.title(), 0, l.stats().receiveErrors);
        }
    }

    @Test
    public void repeatsAreDroppedAndMovesAreNot() {
        final RadioLink l = link(LinkSettings.defaults());
        feed(l, ascii(SyntheticNmea.rmc("A1", 10.5, 20.25, 0)));
        feed(l, ascii(SyntheticNmea.rmc("A1", 10.5, 20.25, 0)));
        feed(l, ascii(SyntheticNmea.rmc("A1", 10.6, 20.25, 5000)));
        assertEquals(2, xml.size());
        assertEquals(info.get(0).uid, info.get(1).uid);
        assertEquals(1, l.stats().duplicates);
    }

    @Test
    public void aRadioWithoutAnIdStillShows() {
        feed(link(LinkSettings.defaults()), ascii(SyntheticNmea.sentence("GPGLL,1030.0,N,02015.0,E,010203,A")));
        assertEquals("efjlink-p25-no-id", info.get(0).uid);
        assertTrue(xml.get(0).contains("P25 radio (no ID)"));
    }

    @Test
    public void noFixIsCountedAndPutsNothingOnTheMap() {
        final RadioLink l = link(LinkSettings.defaults());
        feed(l, ascii(SyntheticNmea.sentence("GPRMC,010203,V,,,,,,,010100,,") + "\r\n"));
        assertEquals(0, xml.size());
        assertEquals(1, l.stats().radioNoFix);
    }

    @Test
    public void damagedSentencesAreErrorsButOrdinaryTextIsNot() {
        final RadioLink l = link(LinkSettings.defaults());
        feed(l, ascii("$GPRMC,010203,A,1030.0,N,02015.0,E,,,010100,,*00\r\n"));
        assertEquals(1, l.stats().receiveErrors);
        feed(l, ascii("it cost $5 and *30 more\r\n$GPRMC,0102\r\n"));
        assertEquals(1, l.stats().receiveErrors);
        assertEquals(0, xml.size());
    }

    @Test
    public void aCutOffSentenceDoesNotHideTheNextOne() {
        feed(link(LinkSettings.defaults()),
                ascii("$GPRMC,010203,A,10" + SyntheticNmea.sentence("GPGLL,1030.0,N,02015.0,E,010203,A")));
        assertEquals(1, xml.size());
    }

    @Test
    public void theSimulatedGpsRadioReachesTheMap() {
        final LinkSettings s = LinkSettings.builder().simulatedPeers(2).simulatedRadioGps(true)
                .pliIntervalSeconds(10).simulatedLossRate(0).build();
        final SimulatedChannel ch = new SimulatedChannel(clock, new Random(4), 960, 150, 0);
        final RadioLink mine = new RadioLink(ch.newRadio("ME"), s, clock, new Random(5), "ME", this);
        mine.open();
        final SyntheticPeers peers = new SyntheticPeers(ch, s, clock, new Random(6), () -> new double[]{10.5, 20.25});
        peers.start();
        for (int t = 0; t < 120_000; t += 100) {
            peers.tick();
            mine.pump();
            clock.advance(100);
        }
        peers.stop();
        final LinkStats st = mine.stats();
        assertTrue("GPS positions " + st.radioPositions, st.radioPositions >= 6);
        assertTrue("other units " + st.framesReceived, st.framesReceived > st.radioPositions);
        assertTrue(info.stream().anyMatch(i -> i.uid.equals("efjlink-p25-" + SyntheticPeers.GPS_UNIT)));
    }
}
