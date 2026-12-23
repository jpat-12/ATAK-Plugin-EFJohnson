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
import com.efjlink.core.cot.PliBuilder;
import com.efjlink.core.link.LinkSession;
import com.efjlink.core.link.LinkStats;
import com.efjlink.core.radio.RadioTransport;

import java.security.SecureRandom;

/** Connects ATAK to the shared {@link LinkSession}: self marker, pre-send hook, and CoT injection. */
final class LinkController implements LinkSession.Host, CommsMapComponent.PreSendProcessor {

    interface StateListener {
        void onLinkStateChanged();
    }

    private static final String TAG = "EFJLink";

    private final Context context;
    private final SharedPreferences atakPrefs;
    private final SettingsPrefs settingsPrefs;
    private final StateListener stateListener;
    private final LinkSession session;
    private boolean preSendRegistered;

    LinkController(Context context, SharedPreferences atakPrefs, StateListener stateListener) {
        this.context = context;
        this.atakPrefs = atakPrefs;
        this.settingsPrefs = new SettingsPrefs(atakPrefs);
        this.stateListener = stateListener;
        this.session = new LinkSession(this, settingsPrefs.load(), new SecureRandom());
    }

    LinkSettings settings() {
        return session.settings();
    }

    void updateSettings(LinkSettings s) {
        settingsPrefs.save(s);
        session.updateSettings(s);
    }

    boolean isRunning() {
        return session.isRunning();
    }

    RadioTransport.State transportState() {
        return session.transportState();
    }

    String transportDetail() {
        return session.transportDetail();
    }

    LinkStats stats() {
        return session.stats();
    }

    String peersSummary() {
        return session.peersSummary();
    }

    void start() {
        registerPreSend();
        session.start();
    }

    void stop() {
        session.stop();
    }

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
        if (session.isRunning() && event != null && event.isValid()) {
            session.sendCopy(event.toString());
        }
    }

    // --- LinkSession.Host ---

    @Override
    public String selfUid() {
        return MapView.getDeviceUid();
    }

    @Override
    public PliBuilder selfPosition() {
        final MapView mv = MapView.getMapView();
        final Marker self = mv == null ? null : mv.getSelfMarker();
        final GeoPoint p = self == null ? null : self.getPoint();
        if (p == null || !p.isValid()) {
            return null;
        }
        return new PliBuilder()
                .uid(MapView.getDeviceUid())
                .callsign(mv.getDeviceCallsign())
                .type(self.getType())
                .point(p.getLatitude(), p.getLongitude())
                .hae(p.getAltitude())
                .ce(p.getCE())
                .track(self.getTrackHeading(), self.getTrackSpeed())
                .group(atakPrefs.getString("locationTeam", "Cyan"),
                        atakPrefs.getString("atakRoleType", "Team Member"));
    }

    /** The self marker, or the map centre if there is no fix. */
    @Override
    public double[] simulatorCentre() {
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

    @Override
    public RadioTransport newSerialTransport(LinkSettings s) {
        return new UsbSerialTransport(context, s.baudRate);
    }

    @Override
    public void inject(String xml) {
        final CotEvent event = CotEvent.parse(xml);
        if (event != null && event.isValid()) {
            CotMapComponent.getInternalDispatcher().dispatch(event);
        }
    }

    @Override
    public void onLinkStateChanged() {
        stateListener.onLinkStateChanged();
    }

    @Override
    public void logError(String message, Throwable cause) {
        Log.e(TAG, message, cause);
    }
}
