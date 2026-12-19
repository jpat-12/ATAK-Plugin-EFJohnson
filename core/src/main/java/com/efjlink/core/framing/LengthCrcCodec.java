package com.efjlink.core.framing;

/**
 * Frames as {@code 0x7E, length (2 bytes, big-endian), payload, CRC-16 (2 bytes)},
 * the shape sketched in FEASIBILITY_REPORT.md section 3.4. The CRC covers the
 * length and the payload. After a bad CRC the decoder searches again for the
 * next start byte, starting just after the false one, so one corrupt frame
 * costs at most that frame.
 */
public final class LengthCrcCodec implements FrameCodec {

    static final int START = 0x7E;
    private static final int HEADER = 3;
    private static final int TRAILER = 2;

    private final int maxPayload;

    public LengthCrcCodec(int maxPayload) {
        if (maxPayload < 1 || maxPayload > 0xFFFF) {
            throw new IllegalArgumentException("maxPayload must be 1..65535");
        }
        this.maxPayload = maxPayload;
    }

    @Override
    public int maxPayload() {
        return maxPayload;
    }

    @Override
    public byte[] encode(byte[] payload) {
        if (payload.length > maxPayload) {
            throw new IllegalArgumentException("payload of " + payload.length + " bytes exceeds " + maxPayload);
        }
        final byte[] out = new byte[HEADER + payload.length + TRAILER];
        out[0] = (byte) START;
        out[1] = (byte) (payload.length >>> 8);
        out[2] = (byte) payload.length;
        System.arraycopy(payload, 0, out, HEADER, payload.length);
        final int crc = Crc16.ccittFalse(out, 1, 2 + payload.length);
        out[HEADER + payload.length] = (byte) (crc >>> 8);
        out[HEADER + payload.length + 1] = (byte) crc;
        return out;
    }

    @Override
    public FrameDecoder newDecoder(FrameSink sink) {
        return new Decoder(sink, maxPayload);
    }

    private static final class Decoder implements FrameDecoder {
        private final FrameSink sink;
        private final int max;
        // Holds the bytes of the frame being assembled, starting at its 0x7E.
        private final byte[] buf;
        private int len;

        Decoder(FrameSink sink, int max) {
            this.sink = sink;
            this.max = max;
            this.buf = new byte[HEADER + max + TRAILER];
        }

        @Override
        public void accept(byte[] data, int off, int count) {
            for (int i = off; i < off + count; i++) {
                push(data[i]);
            }
        }

        private void push(byte b) {
            if (len == 0 && (b & 0xFF) != START) {
                return;
            }
            buf[len++] = b;
            process();
        }

        private void process() {
            while (len >= HEADER) {
                final int payloadLen = ((buf[1] & 0xFF) << 8) | (buf[2] & 0xFF);
                if (payloadLen == 0 || payloadLen > max) {
                    sink.onFrameError("bad frame length " + payloadLen);
                    resync();
                    continue;
                }
                final int total = HEADER + payloadLen + TRAILER;
                if (len < total) {
                    return;
                }
                final int crc = Crc16.ccittFalse(buf, 1, 2 + payloadLen);
                final int got = ((buf[HEADER + payloadLen] & 0xFF) << 8) | (buf[HEADER + payloadLen + 1] & 0xFF);
                if (crc != got) {
                    sink.onFrameError("CRC mismatch");
                    resync();
                    continue;
                }
                final byte[] frame = new byte[payloadLen];
                System.arraycopy(buf, HEADER, frame, 0, payloadLen);
                sink.onFrame(frame);
                len = 0;
                return;
            }
        }

        /** Drops the false start byte and restarts from the next 0x7E already buffered. */
        private void resync() {
            int next = -1;
            for (int i = 1; i < len; i++) {
                if ((buf[i] & 0xFF) == START) {
                    next = i;
                    break;
                }
            }
            if (next < 0) {
                len = 0;
                return;
            }
            System.arraycopy(buf, next, buf, 0, len - next);
            len -= next;
        }

        @Override
        public void reset() {
            len = 0;
        }
    }
}
