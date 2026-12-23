package com.efjlink.core.framing;

/**
 * How frames are marked on the serial line between the tablet and the radio.
 *
 * <p>The radio's byte format in P25 Packet Data mode is not documented in the
 * operating manual (FEASIBILITY_REPORT.md section 7), so the codec is a setting
 * rather than a constant: SLIP is the working guess, and the length-plus-CRC
 * form is for a radio that turns out to pass bytes through untouched.
 */
public interface FrameCodec {

    byte[] encode(byte[] payload);

    FrameDecoder newDecoder(FrameSink sink);

    /** Largest payload a decoder accepts; anything longer is dropped as an error. */
    int maxPayload();
}
