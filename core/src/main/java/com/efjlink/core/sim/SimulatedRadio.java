package com.efjlink.core.sim;

import com.efjlink.core.radio.RadioTransport;

/**
 * Stands in for a 5112 in P25 Packet Data mode: whatever is written to its
 * "serial port" goes out on the {@link SimulatedChannel}, and whatever the
 * channel delivers comes back out of the port. It passes bytes through
 * untouched, which is the behaviour the plugin hopes the real radio has.
 */
public final class SimulatedRadio implements RadioTransport {

    private final SimulatedChannel channel;
    private final String name;
    private volatile Listener listener;
    private volatile State state = State.DISCONNECTED;

    SimulatedRadio(SimulatedChannel channel, String name) {
        this.channel = channel;
        this.name = name;
    }

    @Override
    public void open(Listener l) {
        listener = l;
        state = State.CONNECTED;
        l.onStateChanged(State.CONNECTED, "Simulated radio " + name);
    }

    @Override
    public boolean write(byte[] data) {
        if (state != State.CONNECTED) {
            return false;
        }
        channel.transmit(this, data);
        return true;
    }

    @Override
    public void close() {
        final Listener l = listener;
        state = State.DISCONNECTED;
        channel.remove(this);
        if (l != null) {
            l.onStateChanged(State.DISCONNECTED, "Closed");
        }
        listener = null;
    }

    @Override
    public State state() {
        return state;
    }

    @Override
    public String describe() {
        return "Simulated radio " + name;
    }

    boolean isOpen() {
        return state == State.CONNECTED;
    }

    void deliver(byte[] data, int off, int len) {
        final Listener l = listener;
        if (l != null && state == State.CONNECTED) {
            l.onBytes(data, off, len);
        }
    }
}
