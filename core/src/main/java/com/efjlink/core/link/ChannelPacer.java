package com.efjlink.core.link;

import java.util.Random;

/**
 * Decides when this station may transmit, so one tablet cannot hold a shared
 * channel. Two rules:
 *
 * <ul>
 *   <li><b>Duty cycle.</b> After a transmission lasting T, wait until T / dutyCycle
 *       has passed since it started. At 0.25, a 2-second message is followed by
 *       6 seconds of quiet.</li>
 *   <li><b>Listen first.</b> After hearing traffic, wait a hold-off plus a random
 *       extra (up to the hold-off again), so stations that heard the same message
 *       do not all answer at once. The radio does not report carrier on the data
 *       port, so received frames are the only sign of a busy channel.</li>
 * </ul>
 *
 * <p>Every wait, including the first one after {@link #start}, also gets a random
 * extra of up to the hold-off, so two stations that start or finish together do
 * not key up in the same instant and collide.
 */
public final class ChannelPacer {

    private final int bytesPerSecond;
    private final long keyUpMillis;
    private final double dutyCycle;
    private final long rxHoldoffMillis;
    private final Random random;

    private long nextTxAllowed;
    private long rxQuietUntil;

    public ChannelPacer(int bytesPerSecond, long keyUpMillis, double dutyCycle, long rxHoldoffMillis, Random random) {
        if (bytesPerSecond < 1) {
            throw new IllegalArgumentException("bytesPerSecond must be positive");
        }
        if (!(dutyCycle > 0 && dutyCycle <= 1)) {
            throw new IllegalArgumentException("dutyCycle must be in (0, 1]");
        }
        this.bytesPerSecond = bytesPerSecond;
        this.keyUpMillis = Math.max(0, keyUpMillis);
        this.dutyCycle = dutyCycle;
        this.rxHoldoffMillis = Math.max(0, rxHoldoffMillis);
        this.random = random;
    }

    /** Estimated time on the air for a frame of this many bytes, key-up included. */
    public long airtimeMillis(int bytes) {
        return keyUpMillis + (bytes * 1000L + bytesPerSecond - 1) / bytesPerSecond;
    }

    public synchronized boolean mayTransmit(long now) {
        return now >= nextTxAllowed && now >= rxQuietUntil;
    }

    /** Earliest time {@link #mayTransmit} can become true. */
    public synchronized long nextOpportunity() {
        return Math.max(nextTxAllowed, rxQuietUntil);
    }

    /** Call when the link opens. */
    public synchronized void start(long now) {
        nextTxAllowed = now + jitter();
        rxQuietUntil = 0;
    }

    public synchronized void onTransmit(long now, int bytes) {
        final long air = airtimeMillis(bytes);
        nextTxAllowed = now + (long) Math.ceil(air / dutyCycle) + jitter();
    }

    public synchronized void onReceive(long now) {
        rxQuietUntil = Math.max(rxQuietUntil, now + rxHoldoffMillis + jitter());
    }

    private long jitter() {
        return rxHoldoffMillis == 0 ? 0 : (long) (random.nextDouble() * rxHoldoffMillis);
    }
}
