package com.efjlink.core.framing;

import java.io.ByteArrayOutputStream;

/**
 * SLIP framing as in RFC 1055. The 5100 manual names SLIP as the radio's
 * other data connection (section 5.17.10), which is why it is the default guess
 * for the RS-232 port too.
 */
public final class SlipCodec implements FrameCodec {

    static final int END = 0xC0;
    static final int ESC = 0xDB;
    static final int ESC_END = 0xDC;
    static final int ESC_ESC = 0xDD;

    private final int maxPayload;

    public SlipCodec(int maxPayload) {
        if (maxPayload < 1) {
            throw new IllegalArgumentException("maxPayload must be positive");
        }
        this.maxPayload = maxPayload;
    }

    @Override
    public int maxPayload() {
        return maxPayload;
    }

    @Override
    public byte[] encode(byte[] payload) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream(payload.length + 8);
        // A leading END flushes any line noise the receiver has collected (RFC 1055).
        out.write(END);
        for (byte b : payload) {
            final int v = b & 0xFF;
            if (v == END) {
                out.write(ESC);
                out.write(ESC_END);
            } else if (v == ESC) {
                out.write(ESC);
                out.write(ESC_ESC);
            } else {
                out.write(v);
            }
        }
        out.write(END);
        return out.toByteArray();
    }

    @Override
    public FrameDecoder newDecoder(FrameSink sink) {
        return new Decoder(sink, maxPayload);
    }

    private static final class Decoder implements FrameDecoder {
        private final FrameSink sink;
        private final int max;
        private final byte[] buf;
        private int len;
        private boolean escaped;
        private boolean discarding;
        private String discardReason;

        Decoder(FrameSink sink, int max) {
            this.sink = sink;
            this.max = max;
            this.buf = new byte[max];
        }

        @Override
        public void accept(byte[] data, int off, int count) {
            for (int i = off; i < off + count; i++) {
                final int v = data[i] & 0xFF;
                if (v == END) {
                    endOfFrame();
                    continue;
                }
                if (discarding) {
                    continue;
                }
                if (escaped) {
                    escaped = false;
                    if (v == ESC_END) {
                        put(END);
                    } else if (v == ESC_ESC) {
                        put(ESC);
                    } else {
                        discard("bad SLIP escape");
                    }
                } else if (v == ESC) {
                    escaped = true;
                } else {
                    put(v);
                }
            }
        }

        private void put(int v) {
            if (len == max) {
                discard("frame longer than " + max + " bytes");
                return;
            }
            buf[len++] = (byte) v;
        }

        private void discard(String reason) {
            discarding = true;
            discardReason = reason;
        }

        private void endOfFrame() {
            if (discarding) {
                sink.onFrameError(discardReason);
            } else if (escaped) {
                sink.onFrameError("frame ended inside an escape");
            } else if (len > 0) {
                final byte[] frame = new byte[len];
                System.arraycopy(buf, 0, frame, 0, len);
                sink.onFrame(frame);
            }
            reset();
        }

        @Override
        public void reset() {
            len = 0;
            escaped = false;
            discarding = false;
            discardReason = null;
        }
    }
}
