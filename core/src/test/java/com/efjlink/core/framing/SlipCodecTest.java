package com.efjlink.core.framing;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SlipCodecTest {

    static final class Collect implements FrameSink {
        final List<byte[]> frames = new ArrayList<>();
        final List<String> errors = new ArrayList<>();

        @Override
        public void onFrame(byte[] payload) {
            frames.add(payload);
        }

        @Override
        public void onFrameError(String reason) {
            errors.add(reason);
        }
    }

    private static byte[] bytes(int... v) {
        final byte[] b = new byte[v.length];
        for (int i = 0; i < v.length; i++) {
            b[i] = (byte) v[i];
        }
        return b;
    }

    @Test
    public void escapesEndAndEscBytesAsRfc1055() {
        final byte[] enc = new SlipCodec(64).encode(bytes(0x01, 0xC0, 0xDB, 0x02));
        assertArrayEquals(bytes(0xC0, 0x01, 0xDB, 0xDC, 0xDB, 0xDD, 0x02, 0xC0), enc);
    }

    @Test
    public void roundTripsRandomPayloadsDeliveredOneByteAtATime() {
        final SlipCodec codec = new SlipCodec(2048);
        final Collect sink = new Collect();
        final FrameDecoder dec = codec.newDecoder(sink);
        final Random r = new Random(7);
        final List<byte[]> sent = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            final byte[] p = new byte[1 + r.nextInt(500)];
            r.nextBytes(p);
            sent.add(p);
            for (byte b : codec.encode(p)) {
                dec.accept(new byte[]{b}, 0, 1);
            }
        }
        assertEquals(sent.size(), sink.frames.size());
        for (int i = 0; i < sent.size(); i++) {
            assertArrayEquals(sent.get(i), sink.frames.get(i));
        }
        assertTrue(sink.errors.isEmpty());
    }

    @Test
    public void dropsOversizeFrameAndRecoversOnNextEnd() {
        final SlipCodec small = new SlipCodec(4);
        final Collect sink = new Collect();
        final FrameDecoder dec = small.newDecoder(sink);
        final byte[] tooBig = new SlipCodec(64).encode(bytes(1, 2, 3, 4, 5, 6));
        dec.accept(tooBig, 0, tooBig.length);
        final byte[] ok = small.encode(bytes(9, 8));
        dec.accept(ok, 0, ok.length);
        assertEquals(1, sink.errors.size());
        assertEquals(1, sink.frames.size());
        assertArrayEquals(bytes(9, 8), sink.frames.get(0));
    }

    @Test
    public void badEscapeIsAnError() {
        final Collect sink = new Collect();
        final FrameDecoder dec = new SlipCodec(64).newDecoder(sink);
        final byte[] bad = bytes(0xC0, 0x01, 0xDB, 0x55, 0x02, 0xC0);
        dec.accept(bad, 0, bad.length);
        assertEquals(0, sink.frames.size());
        assertEquals(1, sink.errors.size());
    }

    @Test
    public void emptyFramesBetweenEndsAreIgnored() {
        final Collect sink = new Collect();
        final FrameDecoder dec = new SlipCodec(64).newDecoder(sink);
        final byte[] noise = bytes(0xC0, 0xC0, 0xC0);
        dec.accept(noise, 0, noise.length);
        assertTrue(sink.frames.isEmpty());
        assertTrue(sink.errors.isEmpty());
    }
}
