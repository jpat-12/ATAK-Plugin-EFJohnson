package com.efjlink.core.framing;

/**
 * Turns serial bytes back into frames. The serial port hands bytes over in
 * whatever chunks it likes, so a decoder keeps its state between calls.
 */
public interface FrameDecoder {

    void accept(byte[] buf, int off, int len);

    /** Forget any partly received frame, for example after the port reconnects. */
    void reset();
}
