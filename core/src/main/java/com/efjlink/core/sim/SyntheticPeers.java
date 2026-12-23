package com.efjlink.core.sim;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.cot.CotInfo;
import com.efjlink.core.cot.MessageClass;
import com.efjlink.core.cot.PliBuilder;
import com.efjlink.core.link.RadioLink;
import com.efjlink.core.link.Scheduler;
import com.efjlink.core.radio.RadioTransport;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Fabricated units for the simulator. Each one has its own simulated radio and
 * its own {@link RadioLink}, so its position reports go through the same
 * queue, pacing, framing and channel as the operator's, and collide with them
 * the same way. They walk slowly around a centre point the caller supplies,
 * normally the operator's own position.
 *
 * <p>All names and positions are synthetic: callsigns are {@code SIM-1},
 * {@code SIM-2} and so on, and uids start {@code efjlink-sim-}.
 */
public final class SyntheticPeers {

    /** Supplies the point the fake units circle, or null when none is known yet. */
    public interface Centre {
        double[] latLon();
    }

    private static final class Peer {
        final String uid;
        final String callsign;
        final RadioLink link;
        final double radiusMetres;
        final double angularSpeed;
        double angle;
        long nextPliAt;

        Peer(String uid, String callsign, RadioLink link, double radiusMetres, double angularSpeed,
             double angle, long nextPliAt) {
            this.uid = uid;
            this.callsign = callsign;
            this.link = link;
            this.radiusMetres = radiusMetres;
            this.angularSpeed = angularSpeed;
            this.angle = angle;
            this.nextPliAt = nextPliAt;
        }
    }

    private static final double METRES_PER_DEGREE = 111_320.0;

    private final List<Peer> peers = new ArrayList<>();
    private final Scheduler scheduler;
    private final Centre centre;
    private final long pliIntervalMillis;
    private long received;

    public SyntheticPeers(SimulatedChannel channel, LinkSettings settings, Scheduler scheduler,
                          Random random, Centre centre) {
        this.scheduler = scheduler;
        this.centre = centre;
        this.pliIntervalMillis = settings.pliIntervalSeconds * 1000L;
        final RadioLink.Listener sink = new RadioLink.Listener() {
            @Override
            public void onCotReceived(String xml, CotInfo info) {
                synchronized (SyntheticPeers.this) {
                    received++;
                }
            }

            @Override
            public void onTransportState(RadioTransport.State state, String detail) {
                // Simulated radios have no failure modes worth reporting.
            }
        };
        for (int i = 1; i <= settings.simulatedPeers; i++) {
            final String uid = "efjlink-sim-" + i;
            final RadioLink link = new RadioLink(channel.newRadio("SIM-" + i), settings, scheduler,
                    new Random(random.nextLong()), uid, sink);
            peers.add(new Peer(uid, "SIM-" + i, link,
                    300 + random.nextInt(900),
                    // One lap in 20 to 40 minutes: walking pace on a 300 m to 1.2 km circle.
                    (2 * Math.PI) / ((20 + random.nextInt(20)) * 60.0),
                    random.nextDouble() * 2 * Math.PI,
                    scheduler.now() + random.nextInt((int) Math.max(1, pliIntervalMillis))));
        }
    }

    public void start() {
        for (Peer p : peers) {
            p.link.open();
        }
    }

    public void stop() {
        for (Peer p : peers) {
            p.link.close();
        }
    }

    /** Advances the fake units: queues a position report when one is due, then lets each link send. */
    public void tick() {
        final long now = scheduler.now();
        final double[] c = centre.latLon();
        for (Peer p : peers) {
            if (c != null && now >= p.nextPliAt) {
                p.angle += p.angularSpeed * (pliIntervalMillis / 1000.0);
                final double north = p.radiusMetres * Math.cos(p.angle);
                final double east = p.radiusMetres * Math.sin(p.angle);
                final double lat = c[0] + north / METRES_PER_DEGREE;
                final double lon = c[1] + east / (METRES_PER_DEGREE * Math.max(0.01, Math.cos(Math.toRadians(c[0]))));
                final double course = (Math.toDegrees(p.angle) + 90 + 360) % 360;
                final double speed = p.angularSpeed * p.radiusMetres;
                final String xml = new PliBuilder()
                        .uid(p.uid)
                        .callsign(p.callsign)
                        .point(lat, lon)
                        .ce(10)
                        .track(course, speed)
                        .group("Cyan", "Team Member")
                        .time(now)
                        .staleAfter(Math.max(90, 3 * pliIntervalMillis / 1000))
                        .build();
                p.link.submit(xml, MessageClass.PLI);
                p.nextPliAt = now + pliIntervalMillis;
            }
            p.link.pump();
        }
    }

    public int count() {
        return peers.size();
    }

    /** Messages from the operator that the fake units heard. */
    public synchronized long received() {
        return received;
    }

    public String describe() {
        return String.format(Locale.US, "%d simulated unit%s", peers.size(), peers.size() == 1 ? "" : "s");
    }
}
