package com.efjlink.core.link;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.cot.CotInfo;
import com.efjlink.core.cot.CotSlimmer;
import com.efjlink.core.cot.MessageClass;
import com.efjlink.core.cot.PliBuilder;
import com.efjlink.core.radio.RadioTransport;
import com.efjlink.core.sim.SimulatedChannel;
import com.efjlink.core.sim.SyntheticPeers;

import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Runs the link inside a TAK client: start and stop, the worker thread, the
 * position report timer, and the simulator. The ATAK and TAKX plugins each
 * supply a {@link Host} and share everything else.
 *
 * <ul>
 *   <li><b>Own position:</b> a compact PLI every PLI interval, instead of the client's full PLI.</li>
 *   <li><b>Chat and map items the user sends:</b> passed to {@link #sendCopy}, slimmed, and
 *       queued. The channel is broadcast, so a message sent to one contact still
 *       reaches every radio on the channel.</li>
 *   <li><b>Received CoT:</b> handed to {@link Host#inject}.</li>
 * </ul>
 *
 * All link work runs on one worker thread.
 */
public final class LinkSession implements RadioLink.Listener {

    /** What the session needs from the TAK client it runs in. */
    public interface Host {
        String selfUid();

        /**
         * This station's position with uid, callsign, type, point and group filled in,
         * or null when there is no fix. The session adds the times.
         */
        PliBuilder selfPosition();

        /** Where the simulated units walk, as latitude and longitude, or null when unknown. */
        double[] simulatorCentre();

        /** The serial connection to a real radio. */
        RadioTransport newSerialTransport(LinkSettings settings);

        /** Shows a received, already checked CoT event. Called on the link's or the transport's thread. */
        void inject(String xml);

        /** The state, detail or settings changed; redraw. May be called on any thread. */
        void onLinkStateChanged();

        void logError(String message, Throwable cause);
    }

    private static final long TICK_MILLIS = 200;

    private final Host host;
    private final Random random;
    private final CotSlimmer slimmer = CotSlimmer.defaults();

    private volatile ScheduledExecutorService executor;
    private volatile RadioLink link;
    private volatile SyntheticPeers peers;
    private volatile LinkSettings settings;
    private volatile RadioTransport.State transportState = RadioTransport.State.DISCONNECTED;
    private volatile String transportDetail = "Stopped";
    private volatile boolean running;
    private Scheduler scheduler;
    private long nextPliAt;

    public LinkSession(Host host, LinkSettings settings, Random random) {
        this.host = host;
        this.settings = settings;
        this.random = random;
    }

    public LinkSettings settings() {
        return settings;
    }

    /** Applies new settings, restarting the link if it is running. */
    public synchronized void updateSettings(LinkSettings s) {
        settings = s;
        if (running) {
            stop();
            start();
        }
    }

    public boolean isRunning() {
        return running;
    }

    public RadioTransport.State transportState() {
        return transportState;
    }

    public String transportDetail() {
        return transportDetail;
    }

    /** Counters, or null while stopped. */
    public LinkStats stats() {
        final RadioLink l = link;
        return l == null ? null : l.stats();
    }

    /** One line about the simulated units, or null when there are none. */
    public String peersSummary() {
        final SyntheticPeers p = peers;
        return p == null ? null : p.describe() + ", received " + p.received() + " copies of your messages";
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        final LinkSettings s = settings;
        final ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor(r -> {
            final Thread t = new Thread(r, "efjlink");
            t.setDaemon(true);
            return t;
        });
        executor = ex;
        scheduler = new ExecutorScheduler(ex);
        final RadioTransport transport;
        final SyntheticPeers p;
        if (s.transport == LinkSettings.TransportKind.USB_SERIAL) {
            transport = host.newSerialTransport(s);
            p = null;
        } else {
            final SimulatedChannel channel = new SimulatedChannel(scheduler, random, s.airBytesPerSecond,
                    s.keyUpMillis, s.simulatedLossRate);
            transport = channel.newRadio("THIS DEVICE");
            p = new SyntheticPeers(channel, s, scheduler, random, host::simulatorCentre);
        }
        final RadioLink l = new RadioLink(transport, s, scheduler, random, host.selfUid(), this);
        peers = p;
        link = l;
        running = true;
        nextPliAt = 0;
        ex.execute(() -> {
            l.open();
            if (p != null) {
                p.start();
            }
        });
        ex.scheduleWithFixedDelay(this::tick, TICK_MILLIS, TICK_MILLIS, TimeUnit.MILLISECONDS);
        host.onLinkStateChanged();
    }

    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        final RadioLink l = link;
        final SyntheticPeers p = peers;
        final ScheduledExecutorService ex = executor;
        ex.execute(() -> {
            if (p != null) {
                p.stop();
            }
            l.close();
        });
        ex.shutdown();
        try {
            ex.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        link = null;
        peers = null;
        executor = null;
        transportState = RadioTransport.State.DISCONNECTED;
        transportDetail = "Stopped";
        host.onLinkStateChanged();
    }

    /**
     * Queues a copy of a CoT event the client is sending. Own position is skipped
     * because the session sends its own compact version, and so is anything the
     * settings leave out.
     */
    public void sendCopy(String xml) {
        final RadioLink l = link;
        final ScheduledExecutorService ex = executor;
        if (!running || l == null || ex == null) {
            return;
        }
        final CotInfo info = CotInfo.parse(xml);
        if (info == null) {
            return;
        }
        final MessageClass c = MessageClass.classify(info.type, info.uid, host.selfUid());
        final LinkSettings s = settings;
        if (info.uid.equals(host.selfUid()) || (c == MessageClass.CHAT && !s.sendChat)
                || (c == MessageClass.MAP && !s.sendMapData)) {
            return;
        }
        final String slim = slimmer.slim(xml);
        try {
            ex.execute(() -> l.submit(slim, c));
        } catch (RejectedExecutionException ignored) {
            // The link stopped between the check above and now.
        }
    }

    private void tick() {
        try {
            if (!running) {
                return;
            }
            final RadioLink l = link;
            final SyntheticPeers p = peers;
            final long now = scheduler.now();
            if (now >= nextPliAt) {
                final int interval = settings.pliIntervalSeconds;
                final PliBuilder self = host.selfPosition();
                if (self != null) {
                    l.submit(self.time(now).staleAfter(Math.max(90, 3L * interval)).build(), MessageClass.PLI);
                }
                nextPliAt = now + interval * 1000L;
            }
            if (p != null) {
                p.tick();
            }
            l.pump();
        } catch (RuntimeException e) {
            // A failure here must not kill the scheduled task, or the link goes silent.
            host.logError("link tick failed", e);
        }
    }

    // --- RadioLink.Listener ---

    @Override
    public void onCotReceived(String xml, CotInfo info) {
        host.inject(xml);
    }

    @Override
    public void onTransportState(RadioTransport.State state, String detail) {
        transportState = state;
        transportDetail = detail;
        host.onLinkStateChanged();
    }
}
