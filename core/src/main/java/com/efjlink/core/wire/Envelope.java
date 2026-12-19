package com.efjlink.core.wire;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The three-byte header in front of every CoT message this plugin puts on the air:
 * {@code 0xEF, version, flags}. The magic byte lets a receiver ignore other data
 * that shares the channel, and the version leaves room to change the format later.
 * Flag bit 0 means the body is gzip-compressed UTF-8; otherwise it is plain UTF-8.
 */
public final class Envelope {

    public static final int MAGIC = 0xEF;
    public static final int VERSION = 1;
    public static final int FLAG_GZIP = 0x01;
    static final int HEADER = 3;

    /** Inflated CoT larger than this is refused, so a small frame cannot expand without limit. */
    public static final int MAX_XML_BYTES = 32 * 1024;

    private Envelope() {
    }

    /**
     * Wraps CoT XML. With {@code compress} set, the body is gzipped only when that
     * makes it smaller, since gzip adds about 20 bytes to short messages.
     */
    public static byte[] wrap(String xml, boolean compress) {
        final byte[] plain = xml.getBytes(StandardCharsets.UTF_8);
        byte[] body = plain;
        int flags = 0;
        if (compress) {
            final byte[] gz = gzip(plain);
            if (gz.length < plain.length) {
                body = gz;
                flags |= FLAG_GZIP;
            }
        }
        final byte[] out = new byte[HEADER + body.length];
        out[0] = (byte) MAGIC;
        out[1] = (byte) VERSION;
        out[2] = (byte) flags;
        System.arraycopy(body, 0, out, HEADER, body.length);
        return out;
    }

    public static String unwrap(byte[] frame) throws WireException {
        if (frame.length <= HEADER) {
            throw new WireException("frame too short");
        }
        if ((frame[0] & 0xFF) != MAGIC) {
            throw new WireException("not an EFJ Link frame");
        }
        if ((frame[1] & 0xFF) != VERSION) {
            throw new WireException("unsupported version " + (frame[1] & 0xFF));
        }
        final int flags = frame[2] & 0xFF;
        if ((flags & ~FLAG_GZIP) != 0) {
            throw new WireException("unknown flags 0x" + Integer.toHexString(flags));
        }
        final byte[] body;
        if ((flags & FLAG_GZIP) != 0) {
            body = gunzip(frame, HEADER, frame.length - HEADER);
        } else {
            if (frame.length - HEADER > MAX_XML_BYTES) {
                throw new WireException("message too large");
            }
            body = new byte[frame.length - HEADER];
            System.arraycopy(frame, HEADER, body, 0, body.length);
        }
        return new String(body, StandardCharsets.UTF_8);
    }

    private static byte[] gzip(byte[] data) {
        try {
            final ByteArrayOutputStream bos = new ByteArrayOutputStream(data.length);
            try (GZIPOutputStream gz = new GZIPOutputStream(bos)) {
                gz.write(data);
            }
            return bos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("gzip to memory failed", e);
        }
    }

    private static byte[] gunzip(byte[] data, int off, int len) throws WireException {
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(data, off, len))) {
            final ByteArrayOutputStream out = new ByteArrayOutputStream(len * 4);
            final byte[] chunk = new byte[1024];
            int total = 0;
            int n;
            while ((n = in.read(chunk)) > 0) {
                total += n;
                if (total > MAX_XML_BYTES) {
                    throw new WireException("message too large after decompression");
                }
                out.write(chunk, 0, n);
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new WireException("bad gzip body", e);
        }
    }
}
