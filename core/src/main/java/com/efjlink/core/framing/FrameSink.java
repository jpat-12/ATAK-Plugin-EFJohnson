package com.efjlink.core.framing;

/** Receives each complete frame a {@link FrameDecoder} recovers from the byte stream. */
public interface FrameSink {

    void onFrame(byte[] payload);

    /** A frame was started but had to be thrown away (bad check, too long, bad escape). */
    void onFrameError(String reason);
}
