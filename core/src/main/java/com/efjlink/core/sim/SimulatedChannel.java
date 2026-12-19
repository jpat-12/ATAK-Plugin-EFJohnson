package com.efjlink.core.sim;

import com.efjlink.core.link.Scheduler;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A shared VHF channel for simulated radios: single hop, everyone hears everyone,
 * as on a P25 conventional channel (report section 2.4).
 *
 * <p>A transmission occupies the channel for its airtime. If two transmissions
 * overlap, both are lost at every receiver, as P25 data would fail its checks.
 * Each receiver can also lose a frame at random. Bytes arrive at the receiving
 * radio's serial port in random-sized chunks, to exercise the frame decoders the
 * way a real USB serial port does.
 */
public final class SimulatedChannel {

    private static final class Transmission {
        final SimulatedRadio from;
        final byte[] data;
        final long start;
        final long end;
        boolean collided;

        Transmission(SimulatedRadio from, byte[] data, long start, long end) {
            this.from = from;
            this.data = data;
            this.start = start;
            this.end = end;
        }
    }

    private final Scheduler scheduler;
    private final Random random;
    private final int bytesPerSecond;
    private final long keyUpMillis;
    private final double lossRate;
    private final List<SimulatedRadio> radios = new ArrayList<>();
    private final List<Transmission> active = new ArrayList<>();
    private long collisions;
    private long transmissions;

    /**
     * @param bytesPerSecond payload rate over the air; the report estimates about 960 at 9600 bps
     * @param keyUpMillis    time to key the transmitter before data flows
     * @param lossRate       chance, 0 to 1, that a given receiver misses a given frame
     */
    public SimulatedChannel(Scheduler scheduler, Random random, int bytesPerSecond, long keyUpMillis, double lossRate) {
        this.scheduler = scheduler;
        this.random = random;
        this.bytesPerSecond = bytesPerSecond;
        this.keyUpMillis = keyUpMillis;
        this.lossRate = lossRate;
    }

    public synchronized SimulatedRadio newRadio(String name) {
        final SimulatedRadio r = new SimulatedRadio(this, name);
        radios.add(r);
        return r;
    }

    synchronized void remove(SimulatedRadio r) {
        radios.remove(r);
    }

    public synchronized boolean busy() {
        return !active.isEmpty();
    }

    public synchronized long collisions() {
        return collisions;
    }

    public synchronized long transmissions() {
        return transmissions;
    }

    long airtimeMillis(int bytes) {
        return keyUpMillis + (bytes * 1000L + bytesPerSecond - 1) / bytesPerSecond;
    }

    synchronized void transmit(SimulatedRadio from, byte[] data) {
        final long now = scheduler.now();
        final Transmission tx = new Transmission(from, data.clone(), now, now + airtimeMillis(data.length));
        for (Transmission other : active) {
            if (other.end > now) {
                other.collided = true;
                tx.collided = true;
            }
        }
        active.add(tx);
        transmissions++;
        scheduler.schedule(tx.end - now, () -> finish(tx));
    }

    private void finish(Transmission tx) {
        final List<SimulatedRadio> receivers;
        synchronized (this) {
            active.remove(tx);
            if (tx.collided) {
                collisions++;
                return;
            }
            receivers = new ArrayList<>(radios);
        }
        for (SimulatedRadio r : receivers) {
            if (r == tx.from || !r.isOpen()) {
                continue;
            }
            if (lossRate > 0 && random.nextDouble() < lossRate) {
                continue;
            }
            deliverInChunks(r, tx.data);
        }
    }

    private void deliverInChunks(SimulatedRadio r, byte[] data) {
        int off = 0;
        while (off < data.length) {
            final int n = Math.min(data.length - off, 1 + random.nextInt(64));
            r.deliver(data, off, n);
            off += n;
        }
    }
}
