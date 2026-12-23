package com.efjlink.core.wire;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.util.zip.GZIPOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class EnvelopeTest {

    private static final String XML = "<event version=\"2.0\" uid=\"u1\" type=\"a-f-G-U-C\" time=\"t\">"
            + "<point lat=\"1\" lon=\"2\" hae=\"0\" ce=\"9\" le=\"9\"/><detail>"
            + "<contact callsign=\"SIM-1\"/><remarks>repeated repeated repeated repeated repeated</remarks>"
            + "</detail></event>";

    @Test
    public void compressesWhenSmallerAndRoundTrips() throws Exception {
        final byte[] wrapped = Envelope.wrap(XML, true);
        assertEquals(Envelope.MAGIC, wrapped[0] & 0xFF);
        assertEquals(Envelope.FLAG_GZIP, wrapped[2]);
        assertTrue(wrapped.length < XML.length());
        assertEquals(XML, Envelope.unwrap(wrapped));
    }

    @Test
    public void shortMessagesStayPlain() throws Exception {
        final String tiny = "<event uid=\"a\" type=\"b\"/>";
        final byte[] wrapped = Envelope.wrap(tiny, true);
        assertEquals(0, wrapped[2]);
        assertEquals(tiny, Envelope.unwrap(wrapped));
    }

    @Test
    public void rejectsForeignTrafficAndUnknownVersions() {
        expectFailure(new byte[]{0x45, 0x00, 0x00, 0x01, 0x02});
        expectFailure(new byte[]{(byte) 0xEF, 0x02, 0x00, 0x01});
        expectFailure(new byte[]{(byte) 0xEF, 0x01, 0x04, 0x01});
        expectFailure(new byte[]{(byte) 0xEF, 0x01, 0x00});
        expectFailure(new byte[]{(byte) 0xEF, 0x01, 0x01, 0x01, 0x02, 0x03});
    }

    @Test
    public void refusesBodiesThatInflatePastTheLimit() throws Exception {
        final ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(bos)) {
            gz.write(new byte[Envelope.MAX_XML_BYTES + 1]);
        }
        final byte[] body = bos.toByteArray();
        final byte[] frame = new byte[3 + body.length];
        frame[0] = (byte) Envelope.MAGIC;
        frame[1] = (byte) Envelope.VERSION;
        frame[2] = (byte) Envelope.FLAG_GZIP;
        System.arraycopy(body, 0, frame, 3, body.length);
        expectFailure(frame);
    }

    private static void expectFailure(byte[] frame) {
        try {
            Envelope.unwrap(frame);
            fail("expected WireException");
        } catch (WireException expected) {
            // ok
        }
    }
}
