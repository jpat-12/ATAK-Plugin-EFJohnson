package com.efjlink.core.radio;

/**
 * The byte pipe to a radio: the USB serial port to a real 5112, or a
 * simulated radio. The link above it does all framing; a transport only moves bytes.
 */
public interface RadioTransport {

    enum State {
        DISCONNECTED,
        CONNECTING,
        CONNECTED,
        ERROR
    }

    interface Listener {
        /** Bytes from the radio, in whatever chunks the port delivered them. */
        void onBytes(byte[] buf, int off, int len);

        void onStateChanged(State state, String detail);
    }

    void open(Listener listener);

    /** Sends bytes to the radio. Returns false if the transport is not connected or the write failed. */
    boolean write(byte[] data);

    void close();

    State state();

    /** Short description for the status screen, for example "Simulated radio" or "FTDI FT232R". */
    String describe();
}
