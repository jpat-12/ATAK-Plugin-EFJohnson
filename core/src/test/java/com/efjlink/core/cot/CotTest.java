package com.efjlink.core.cot;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** All CoT here is fabricated test data. */
public class CotTest {

    @Test
    public void parsesRootAttributes() {
        final CotInfo i = CotInfo.parse("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                + "<event version='2.0' type=\"b-t-f\" uid=\"GeoChat.A.B.1\" time=\"2026-01-01T00:00:00Z\">"
                + "<detail/></event>");
        assertNotNull(i);
        assertEquals("GeoChat.A.B.1", i.uid);
        assertEquals("b-t-f", i.type);
        assertEquals("2026-01-01T00:00:00Z", i.time);
    }

    @Test
    public void attributeNamesMustMatchWholly() {
        final CotInfo i = CotInfo.parse("<event xuid=\"no\" uid=\"yes\" subtype=\"x\" type=\"a-f\"/>");
        assertNotNull(i);
        assertEquals("yes", i.uid);
        assertEquals("a-f", i.type);
    }

    @Test
    public void rejectsDoctypeEntitiesAndNonEvents() {
        assertNull(CotInfo.parse("<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><event uid=\"a\" type=\"b\"/>"));
        assertNull(CotInfo.parse("<other uid=\"a\" type=\"b\"/>"));
        assertNull(CotInfo.parse("<events uid=\"a\" type=\"b\"/>"));
        assertNull(CotInfo.parse("<x/><event uid=\"a\" type=\"b\"/>"));
        assertNull(CotInfo.parse("<event uid=\"\" type=\"b\"/>"));
        assertNull(CotInfo.parse("<event type=\"b\"/>"));
        assertNull(CotInfo.parse(null));
    }

    @Test
    public void classifiesByTypeAndOwner() {
        assertEquals(MessageClass.CHAT, MessageClass.classify("b-t-f", "chat-1", "me"));
        assertEquals(MessageClass.PLI, MessageClass.classify("a-f-G-U-C", "me", "me"));
        assertEquals(MessageClass.MAP, MessageClass.classify("a-f-G-U-C", "marker-7", "me"));
        assertEquals(MessageClass.MAP, MessageClass.classify("u-d-f", "shape", "me"));
        assertTrue(MessageClass.PLI.priority() < MessageClass.CHAT.priority());
        assertTrue(MessageClass.CHAT.priority() < MessageClass.MAP.priority());
    }

    @Test
    public void pliIsCompactAndParsesBack() {
        final String xml = new PliBuilder().uid("ANDROID-test").callsign("Alpha <1>")
                .point(39.123456789, -86.5).hae(250).ce(5).track(90, 1.5)
                .group("Cyan", "Team Lead").time(0L).staleAfter(90).build();
        assertTrue(xml.length() < 450);
        assertTrue(xml.contains("callsign=\"Alpha &lt;1&gt;\""));
        assertTrue(xml.contains("lat=\"39.123457\""));
        assertTrue(xml.contains("time=\"1970-01-01T00:00:00.000Z\""));
        assertTrue(xml.contains("stale=\"1970-01-01T00:01:30.000Z\""));
        assertTrue(xml.contains("<track course=\"90.0\" speed=\"1.5\"/>"));
        final CotInfo i = CotInfo.parse(xml);
        assertNotNull(i);
        assertEquals("ANDROID-test", i.uid);
    }

    @Test
    public void pliLeavesOutUnknownTrack() {
        final String xml = new PliBuilder().uid("u").callsign("c").time(0).build();
        assertFalse(xml.contains("<track"));
        assertFalse(xml.contains("__group"));
    }

    @Test
    public void slimmerRemovesDeviceDetailsOnly() {
        final String in = "<event uid=\"u\" type=\"a-f\"><detail><takv device=\"x\" version=\"5.6\"/>"
                + "<contact callsign=\"c\"/><status battery=\"80\"/><uid Droid=\"c\"/>"
                + "<precisionlocation altsrc=\"GPS\"/><_flow-tags_ a=\"1\"></_flow-tags_>"
                + "<remarks>status ok</remarks></detail></event>";
        final String out = CotSlimmer.defaults().slim(in);
        assertEquals("<event uid=\"u\" type=\"a-f\"><detail><contact callsign=\"c\"/>"
                + "<remarks>status ok</remarks></detail></event>", out);
    }
}
