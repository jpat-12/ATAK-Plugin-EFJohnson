package com.efjlink.core.framing;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Random;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LengthCrcCodecTest {

    @Test
    public void crcMatchesTheStandardCheckValue() {
        final byte[] check = "123456789".getBytes(StandardCharsets.US_ASCII);
        assertEquals(0x29B1, Crc16.ccittFalse(check, 0, check.length));
    }

    @Test
    public void roundTripsInRandomChunks() {
        final LengthCrcCodec codec = new LengthCrcCodec(1024);
        final SlipCodecTest.Collect sink = new SlipCodecTest.Collect();
        final FrameDecoder dec = codec.newDecoder(sink);
        final Random r = new Random(3);
        final byte[][] sent = new byte[30][];
        final java.io.ByteArrayOutputStream stream = new java.io.ByteArrayOutputStream();
        for (int i = 0; i < sent.length; i++) {
            sent[i] = new byte[1 + r.nextInt(1000)];
            r.nextBytes(sent[i]);
            final byte[] f = codec.encode(sent[i]);
            stream.write(f, 0, f.length);
        }
        final byte[] all = stream.toByteArray();
        int off = 0;
        while (off < all.length) {
            final int n = Math.min(all.length - off, 1 + r.nextInt(100));
            dec.accept(all, off, n);
            off += n;
        }
        assertEquals(sent.length, sink.frames.size());
        for (int i = 0; i < sent.length; i++) {
            assertArrayEquals(sent[i], sink.frames.get(i));
        }
    }

    @Test
    public void corruptFrameIsDroppedAndNextFrameStillArrives() {
        final LengthCrcCodec codec = new LengthCrcCodec(256);
        final SlipCodecTest.Collect sink = new SlipCodecTest.Collect();
        final FrameDecoder dec = codec.newDecoder(sink);
        final byte[] a = codec.encode(new byte[]{1, 2, 3, 4});
        a[4] ^= 0x40;
        final byte[] b = codec.encode(new byte[]{5, 6});
        dec.accept(new byte[]{0x11, 0x22}, 0, 2); // line noise before the first start byte
        dec.accept(a, 0, a.length);
        dec.accept(b, 0, b.length);
        assertEquals(1, sink.frames.size());
        assertArrayEquals(new byte[]{5, 6}, sink.frames.get(0));
        assertTrue(sink.errors.contains("CRC mismatch"));
    }

    @Test
    public void lengthOverLimitIsRejected() {
        final SlipCodecTest.Collect sink = new SlipCodecTest.Collect();
        final FrameDecoder dec = new LengthCrcCodec(16).newDecoder(sink);
        final byte[] f = new LengthCrcCodec(64).encode(new byte[40]);
        dec.accept(f, 0, f.length);
        assertTrue(sink.frames.isEmpty());
        assertTrue(sink.errors.get(0).startsWith("bad frame length"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void encodeRefusesOversizePayload() {
        new LengthCrcCodec(8).encode(new byte[9]);
    }
}
