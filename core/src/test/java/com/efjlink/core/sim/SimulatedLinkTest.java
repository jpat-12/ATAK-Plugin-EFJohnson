package com.efjlink.core.sim;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.cot.CotInfo;
import com.efjlink.core.cot.MessageClass;
import com.efjlink.core.cot.PliBuilder;
import com.efjlink.core.framing.FramingMode;
import com.efjlink.core.link.LinkStats;
import com.efjlink.core.link.ManualScheduler;
import com.efjlink.core.link.RadioLink;
import com.efjlink.core.radio.RadioTransport;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** End-to-end over the simulated channel. All units and positions are fabricated. */
public class SimulatedLinkTest {

    private static final class Inbox implements RadioLink.Listener {
        final List<CotInfo> got = new ArrayList<>();
        RadioTransport.State state;

        @Override
        public void onCotReceived(String xml, CotInfo info) {
            got.add(info);
        }

        @Override
        public void onTransportState(RadioTransport.State s, String detail) {
            state = s;
        }
    }

    private static String pli(String uid, long t) {
        return new PliBuilder().uid(uid).callsign(uid).point(39.0, -86.0).time(t).build();
    }

    private static String chat(String uid) {
        return "<event version=\"2.0\" uid=\"" + uid + "\" type=\"b-t-f\" time=\"t\" how=\"h-g-i-g-o\">"
                + "<point lat=\"0\" lon=\"0\" hae=\"0\" ce=\"9\" le=\"9\"/>"
                + "<detail><remarks>synthetic test message</remarks></detail></event>";
    }

    private static void run(ManualScheduler s, List<RadioLink> links, long millis) {
        for (long t = 0; t < millis; t += 50) {
            for (RadioLink l : links) {
                l.pump();
            }
            s.advance(50);
        }
    }

    private void exchangesMessages(FramingMode framing) {
        final ManualScheduler s = new ManualScheduler(1_000_000);
        final SimulatedChannel ch = new SimulatedChannel(s, new Random(1), 960, 150, 0);
        final LinkSettings settings = LinkSettings.builder().framing(framing).build();
        final Inbox a = new Inbox();
        final Inbox b = new Inbox();
        final RadioLink la = new RadioLink(ch.newRadio("A"), settings, s, new Random(2), "A", a);
        final RadioLink lb = new RadioLink(ch.newRadio("B"), settings, s, new Random(3), "B", b);
        la.open();
        lb.open();
        assertEquals(RadioTransport.State.CONNECTED, a.state);

        la.submit(pli("A", 1), MessageClass.PLI);
        la.submit(chat("chat-1"), MessageClass.CHAT);
        final List<RadioLink> links = new ArrayList<>();
        links.add(la);
        links.add(lb);
        // The radio gives no carrier-sense signal on the data port, so two stations
        // keying up inside each other's airtime collide; stagger them here.
        run(s, links, 10_000);
        lb.submit(pli("B", 1), MessageClass.PLI);
        run(s, links, 20_000);

        assertEquals("collisions", 0, ch.collisions());
        assertEquals(1, a.got.size());
        assertEquals("B", a.got.get(0).uid);
        assertEquals(2, b.got.size());
        assertEquals("A", b.got.get(0).uid);
        assertEquals("chat-1", b.got.get(1).uid);
        final LinkStats st = la.stats();
        assertEquals(2, st.framesSent);
        assertEquals(0, st.queueDepth);
    }

    @Test
    public void exchangesMessagesWithSlip() {
        exchangesMessages(FramingMode.SLIP);
    }

    @Test
    public void exchangesMessagesWithLengthCrc() {
        exchangesMessages(FramingMode.LENGTH_CRC);
    }

    @Test
    public void overlappingTransmissionsCollide() {
        final ManualScheduler s = new ManualScheduler(0);
        final SimulatedChannel ch = new SimulatedChannel(s, new Random(1), 960, 150, 0);
        final SimulatedRadio r1 = ch.newRadio("1");
        final SimulatedRadio r2 = ch.newRadio("2");
        final SimulatedRadio r3 = ch.newRadio("3");
        final int[] heard = new int[1];
        final RadioTransport.Listener l = new RadioTransport.Listener() {
            @Override
            public void onBytes(byte[] buf, int off, int len) {
                heard[0] += len;
            }

            @Override
            public void onStateChanged(RadioTransport.State state, String detail) {
            }
        };
        r1.open(l);
        r2.open(l);
        r3.open(l);
        r1.write(new byte[100]);
        s.advance(50);
        r2.write(new byte[100]);
        s.advance(2000);
        assertEquals(0, heard[0]);
        assertEquals(2, ch.collisions());
        r1.write(new byte[100]);
        s.advance(2000);
        assertEquals(200, heard[0]); // r2 and r3 each hear 100 bytes
    }

    @Test
    public void duplicatesAndOwnEchoesAreDropped() {
        final ManualScheduler s = new ManualScheduler(0);
        final SimulatedChannel ch = new SimulatedChannel(s, new Random(1), 960, 0, 0);
        final LinkSettings settings = LinkSettings.builder().dutyCycle(1).rxHoldoffMillis(0).build();
        final Inbox a = new Inbox();
        final Inbox b = new Inbox();
        final RadioLink la = new RadioLink(ch.newRadio("A"), settings, s, new Random(2), "A", a);
        final RadioLink lb = new RadioLink(ch.newRadio("B"), settings, s, new Random(3), "B", b);
        la.open();
        lb.open();
        final String marker = chat("marker-1").replace("b-t-f", "a-u-G");
        la.submit(marker, MessageClass.MAP);
        final List<RadioLink> links = new ArrayList<>();
        links.add(la);
        links.add(lb);
        run(s, links, 5_000);
        // B relays the same event back (as a misconfigured station might); A must not re-inject it.
        lb.submit(marker, MessageClass.MAP);
        run(s, links, 5_000);
        la.submit(pli("A", 5), MessageClass.PLI);
        run(s, links, 5_000);
        assertEquals(0, a.got.size());
        assertTrue(la.stats().duplicates >= 1);
        assertEquals(2, b.got.size());
    }

    @Test
    public void garbageOnTheChannelCountsAsErrorsNotMessages() {
        final ManualScheduler s = new ManualScheduler(0);
        final SimulatedChannel ch = new SimulatedChannel(s, new Random(1), 960, 0, 0);
        final Inbox b = new Inbox();
        final RadioLink lb = new RadioLink(ch.newRadio("B"), LinkSettings.defaults(), s, new Random(3), "B", b);
        lb.open();
        final SimulatedRadio noisy = ch.newRadio("noise");
        noisy.open(new RadioTransport.Listener() {
            @Override
            public void onBytes(byte[] buf, int off, int len) {
            }

            @Override
            public void onStateChanged(RadioTransport.State state, String detail) {
            }
        });
        noisy.write(new byte[]{(byte) 0xC0, 'h', 'i', (byte) 0xC0});
        s.advance(1000);
        assertEquals(0, b.got.size());
        assertEquals(1, lb.stats().receiveErrors);
    }

    @Test
    public void oversizeMessagesAreDroppedNotSent() {
        final ManualScheduler s = new ManualScheduler(0);
        final SimulatedChannel ch = new SimulatedChannel(s, new Random(1), 960, 0, 0);
        final LinkSettings settings = LinkSettings.builder().maxPayloadBytes(128).compress(false).build();
        final RadioLink la = new RadioLink(ch.newRadio("A"), settings, s, new Random(2), "A", new Inbox());
        la.open();
        final StringBuilder big = new StringBuilder();
        for (int i = 0; i < 50; i++) {
            big.append("<remarks>xxxxxxxx</remarks>");
        }
        la.submit("<event uid=\"m\" type=\"a-u-G\">" + big + "</event>", MessageClass.MAP);
        s.advance(5_000);
        la.pump();
        final LinkStats st = la.stats();
        assertEquals(0, st.framesSent);
        assertEquals(1, st.dropped);
        assertTrue(st.lastError.contains("128-byte limit"));
    }

    @Test
    public void syntheticPeersReachTheOperatorWithLossAndCollisions() {
        final ManualScheduler s = new ManualScheduler(0);
        final Random r = new Random(11);
        final LinkSettings settings = LinkSettings.builder().simulatedPeers(4).pliIntervalSeconds(10)
                .simulatedLossRate(0.1).build();
        final SimulatedChannel ch = new SimulatedChannel(s, r, settings.airBytesPerSecond, settings.keyUpMillis,
                settings.simulatedLossRate);
        final Inbox me = new Inbox();
        final RadioLink mine = new RadioLink(ch.newRadio("ME"), settings, s, new Random(5), "ME", me);
        mine.open();
        final SyntheticPeers peers = new SyntheticPeers(ch, settings, s, r, () -> new double[]{39.17, -86.52});
        peers.start();
        for (long t = 0; t < 120_000; t += 100) {
            peers.tick();
            if (t % 10_000 == 0) {
                mine.submit(pli("ME", t), MessageClass.PLI);
            }
            mine.pump();
            s.advance(100);
        }
        // 4 units x 12 reports in 2 minutes; the pacer and hold-off keep most out of each other's way.
        assertTrue("operator heard " + me.got.size(), me.got.size() >= 30);
        for (CotInfo i : me.got) {
            assertTrue(i.uid.startsWith("efjlink-sim-"));
        }
        assertTrue(peers.received() > 0);
        peers.stop();
    }
}
