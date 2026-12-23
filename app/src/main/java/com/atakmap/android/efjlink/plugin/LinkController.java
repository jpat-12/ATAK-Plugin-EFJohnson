package com.atakmap.android.efjlink.plugin;

import android.content.Context;
import android.content.SharedPreferences;

import com.atakmap.android.cot.CotMapComponent;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.maps.Marker;
import com.atakmap.comms.CommsMapComponent;
import com.atakmap.coremap.cot.event.CotEvent;
import com.atakmap.coremap.log.Log;
import com.atakmap.coremap.maps.coords.GeoPoint;
import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.cot.CotInfo;
import com.efjlink.core.cot.CotSlimmer;
import com.efjlink.core.cot.MessageClass;
import com.efjlink.core.cot.PliBuilder;
import com.efjlink.core.link.LinkStats;
import com.efjlink.core.link.RadioLink;
import com.efjlink.core.link.Scheduler;
import com.efjlink.core.radio.RadioTransport;
import com.efjlink.core.sim.SimulatedChannel;
import com.efjlink.core.sim.SyntheticPeers;

import java.security.SecureRandom;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Connects ATAK to the {@link RadioLink}.
 *
 * <ul>
 *   <li><b>Own position:</b> a compact PLI built from the self marker every
 *       PLI interval, instead of ATAK's full PLI.</li>
 *   <li><b>Chat and map items the user sends:</b> taken from ATAK's pre-send
 *       hook, slimmed, and queued. The channel is broadcast, so a message sent
 *       to one contact still reaches every radio on the channel.</li>
 *   <li><b>Received CoT:</b> injected into ATAK's internal dispatcher, so it
 *       appears on the map and in chat as if it came from a TAK network.</li>
 * </ul>
 *
 * All link work runs on one worker thread.
 */
final class LinkController implements RadioLink.Listener, CommsMapComponent.PreSendProcessor {

    interface StateListener {
        void onLinkStateChanged();
    }

    private static final String TAG = "EFJLink";
    private static final long TICK_MILLIS = 200;

    private final Context context;
    private final SharedPreferences atakPrefs;
    private final SettingsPrefs settingsPrefs;
    private final StateListener stateListener;
    private final CotSlimmer slimmer = CotSlimmer.defaults();
    private final Random random = new SecureRandom();

    private volatile ScheduledExecutorService executor;
    private Scheduler scheduler;
    private volatile RadioLink link;
    private SyntheticPeers peers;
    private LinkSettings settings;
    private volatile RadioTransport.State transportState = RadioTransport.State.DISCONNECTED;
    private volatile String transportDetail = "Stopped";
    private volatile boolean running;
    private long nextPliAt;
    private boolean preSendRegistered;

    LinkController(Context context, SharedPreferences atakPrefs, StateListener stateListener) {
        this.context = context;
        this.atakPrefs = atakPrefs;
        this.settingsPrefs = new SettingsPrefs(atakPrefs);
        this.stateListener = stateListener;
        this.settings = settingsPrefs.load();
    }

    LinkSettings settings() {
        return settings;
    }

    void updateSettings(LinkSettings s) {
        settings = s;
        settingsPrefs.save(s);
        if (running) {
            stop();
            start();
        }
    }

    boolean isRunning() {
        return running;
    }

    RadioTransport.State transportState() {
        return transportState;
    }

    String transportDetail() {
        return transportDetail;
    }

    LinkStats stats() {
        final RadioLink l = link;
        return l == null ? null : l.stats();
    }

    String peersSummary() {
        final SyntheticPeers p = peers;
        return p == null ? null : p.describe() + ", heard " + p.received() + " of your messages";
    }

    synchronized void start() {
        if (running) {
            return;
        }
        final LinkSettings s = settings;
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            final Thread t = new Thread(r, "efjlink");
            t.setDaemon(true);
            return t;
        });
        scheduler = new ExecutorScheduler(executor);
        final RadioTransport transport;
        if (s.transport == LinkSettings.TransportKind.USB_SERIAL) {
            transport = new UsbSerialTransport(context, s.baudRate);
            peers = null;
        } else {
            final SimulatedChannel channel = new SimulatedChannel(scheduler, random, s.airBytesPerSecond,
                    s.keyUpMillis, s.simulatedLossRate);
            transport = channel.newRadio("THIS DEVICE");
            peers = new SyntheticPeers(channel, s, scheduler, random, LinkController::selfLatLon);
        }
        link = new RadioLink(transport, s, scheduler, random, MapView.getDeviceUid(), this);
        running = true;
        nextPliAt = 0;
        registerPreSend();
        executor.execute(() -> {
            link.open();
            if (peers != null) {
                peers.start();
            }
        });
        executor.scheduleWithFixedDelay(this::tick, TICK_MILLIS, TICK_MILLIS, TimeUnit.MILLISECONDS);
        stateListener.onLinkStateChanged();
    }

    synchronized void stop() {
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
        stateListener.onLinkStateChanged();
    }

    private void tick() {
        try {
            if (!running) {
                return;
            }
            final long now = scheduler.now();
            if (now >= nextPliAt) {
                queueSelfPli(now);
                nextPliAt = now + settings.pliIntervalSeconds * 1000L;
            }
            if (peers != null) {
                peers.tick();
            }
            link.pump();
        } catch (RuntimeException e) {
            // A failure here must not kill the scheduled task, or the link goes silent.
            Log.e(TAG, "link tick failed", e);
        }
    }

    private void queueSelfPli(long now) {
        final MapView mv = MapView.getMapView();
        if (mv == null) {
            return;
        }
        final Marker self = mv.getSelfMarker();
        if (self == null) {
            return;
        }
        final GeoPoint p = self.getPoint();
        if (p == null || !p.isValid()) {
            return;
        }
        final String xml = new PliBuilder()
                .uid(MapView.getDeviceUid())
                .callsign(mv.getDeviceCallsign())
                .type(self.getType())
                .point(p.getLatitude(), p.getLongitude())
                .hae(p.getAltitude())
                .ce(p.getCE())
                .track(self.getTrackHeading(), self.getTrackSpeed())
                .group(atakPrefs.getString("locationTeam", "Cyan"),
                        atakPrefs.getString("atakRoleType", "Team Member"))
                .time(now)
                .staleAfter(Math.max(90, 3L * settings.pliIntervalSeconds))
                .build();
        link.submit(xml, MessageClass.PLI);
    }

    /** Where the simulated units walk: around the self marker, or the map centre if there is no fix. */
    private static double[] selfLatLon() {
        final MapView mv = MapView.getMapView();
        if (mv == null) {
            return null;
        }
        final Marker self = mv.getSelfMarker();
        GeoPoint p = self == null ? null : self.getPoint();
        if ((p == null || !p.isValid()) && mv.getCenterPoint() != null) {
            p = mv.getCenterPoint().get();
        }
        return p == null || !p.isValid() ? null : new double[]{p.getLatitude(), p.getLongitude()};
    }

    // --- outbound: ATAK's pre-send hook ---

    private void registerPreSend() {
        if (preSendRegistered) {
            return;
        }
        // ATAK keeps one pre-send processor. This one stays registered for the
        // plugin's lifetime and does nothing while the link is stopped.
        CommsMapComponent.getInstance().registerPreSendProcessor(this);
        preSendRegistered = true;
    }

    @Override
    public void processCotEvent(CotEvent event, String[] toUIDs) {
        final RadioLink l = link;
        if (!running || l == null || event == null || !event.isValid()) {
            return;
        }
        final String selfUid = MapView.getDeviceUid();
        if (selfUid.equals(event.getUID())) {
            return; // Own position goes out as the compact PLI instead.
        }
        final MessageClass c = MessageClass.classify(event.getType(), event.getUID(), selfUid);
        if ((c == MessageClass.CHAT && !settings.sendChat) || (c == MessageClass.MAP && !settings.sendMapData)) {
            return;
        }
        final String xml = slimmer.slim(event.toString());
        final ScheduledExecutorService ex = executor;
        if (ex == null) {
            return;
        }
        try {
            ex.execute(() -> l.submit(xml, c));
        } catch (RejectedExecutionException ignored) {
            // The link stopped between the check above and now.
        }
    }

    // --- inbound: RadioLink.Listener ---

    @Override
    public void onCotReceived(String xml, CotInfo info) {
        final CotEvent event = CotEvent.parse(xml);
        if (event == null || !event.isValid()) {
            return;
        }
        CotMapComponent.getInternalDispatcher().dispatch(event);
    }

    @Override
    public void onTransportState(RadioTransport.State state, String detail) {
        transportState = state;
        transportDetail = detail;
        stateListener.onLinkStateChanged();
    }
}
