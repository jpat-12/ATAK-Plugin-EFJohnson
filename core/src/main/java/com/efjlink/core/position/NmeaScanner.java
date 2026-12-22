package com.efjlink.core.position;

/**
 * Picks NMEA lines out of the bytes coming from the radio, whatever else is
 * around them. It works the same for plain text on the serial port and for text
 * inside SLIP or length-prefixed frames, because none of those change printable
 * characters. A line ends at the checksum's second digit, so no newline is needed.
 */
public final class NmeaScanner {

    public interface Sink {
        /** A complete candidate line, not yet checked. */
        void onLine(String line);
    }

    /** TAG block plus sentence. */
    private static final int MAX_LINE = 80 + NmeaPositionParser.MAX_SENTENCE;

    /** Every sentence starts with '$' and five capitals or digits, such as GPRMC. */
    private static final int ADDRESS_LENGTH = 5;

    private final StringBuilder line = new StringBuilder(MAX_LINE);
    private final Sink sink;
    /** Position of the sentence's '$' in {@link #line}, or -1 while still in a TAG block. */
    private int dollar = -1;

    public NmeaScanner(Sink sink) {
        this.sink = sink;
    }

    public void reset() {
        line.setLength(0);
        dollar = -1;
    }

    public void accept(byte[] buf, int off, int len) {
        for (int i = off; i < off + len; i++) {
            accept(buf[i] & 0xFF);
        }
    }

    private static boolean isAddressChar(char c) {
        return (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
    }

    private void accept(int b) {
        if (b < 0x20 || b > 0x7E) {
            reset();
            return;
        }
        final char c = (char) b;
        if (line.length() == 0) {
            if (c == '$' || c == '\\') {
                line.append(c);
                dollar = c == '$' ? 0 : -1;
            }
            return;
        }
        if (c == '$') {
            // Only a finished TAG block can come before '$'. Anything else is a cut-off line.
            final boolean afterTag = dollar < 0 && line.length() > 1 && line.charAt(line.length() - 1) == '\\';
            if (!afterTag) {
                line.setLength(0);
            }
            dollar = line.length();
            line.append(c);
            return;
        }
        if (dollar >= 0 && line.length() - dollar <= ADDRESS_LENGTH && !isAddressChar(c)) {
            // "$5" in a chat message, or a stray '$' in compressed data: not NMEA.
            reset();
            return;
        }
        line.append(c);
        final int star = line.length() - 3;
        if (dollar >= 0 && star > dollar && line.charAt(star) == '*') {
            final String done = line.toString();
            reset();
            sink.onLine(done);
        } else if (line.length() >= MAX_LINE) {
            reset();
        }
    }
}
