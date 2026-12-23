package com.efjlink.takx;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.cot.PliBuilder;
import com.efjlink.core.link.LinkSession;
import com.efjlink.core.radio.RadioTransport;

import gov.tak.api.comms.commo.ICommonCommoManager;
import gov.tak.api.comms.commo.ICotSendListener;
import gov.tak.api.cot.ICotEventReceiver;
import gov.tak.api.cot.importer.ImportResult;
import gov.tak.api.maps.PointMapItem;
import gov.tak.api.maps.coords.GeoPoint;
import gov.tak.platform.cot.importer.CotImportHelper;
import gov.takx.api.mapobject.IMapObjectManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

/**
 * Connects TAKX to the shared {@link LinkSession}, as LinkController does for
 * ATAK: the self marker, copies of CoT that TAKX sends, and CoT import.
 */
final class TakxHost implements LinkSession.Host {

    private static final Logger log = LoggerFactory.getLogger(TakxHost.class);

    private final IMapObjectManager objects;
    private final ICommonCommoManager commo;
    private final CotImportHelper importer;
    private final Supplier<String> serialPort;
    private volatile Runnable onChange = () -> { };
    private ICotSendListener sendListener;

    TakxHost(IMapObjectManager objects, ICommonCommoManager commo, ICotEventReceiver receiver,
             Supplier<String> serialPort) {
        this.objects = objects;
        this.commo = commo;
        this.importer = new CotImportHelper(receiver);
        this.serialPort = serialPort;
    }

    void onChange(Runnable r) {
        onChange = r;
    }

    /** Starts copying what TAKX sends. The session drops the copies while the link is stopped. */
    synchronized void listenTo(LinkSession session) {
        if (sendListener == null) {
            sendListener = session::sendCopy;
            commo.addCotSendListener(sendListener);
        }
    }

    synchronized void stopListening() {
        if (sendListener != null) {
            commo.removeCotSendListener(sendListener);
            sendListener = null;
        }
    }

    @Override
    public String selfUid() {
        final PointMapItem self = objects.getSelfMarker();
        return self == null ? "" : self.getUid();
    }

    @Override
    public PliBuilder selfPosition() {
        final PointMapItem self = objects.getSelfMarker();
        final GeoPoint p = self == null ? null : self.getPoint();
        if (p == null || !usable(p)) {
            return null;
        }
        final String title = self.getTitle();
        return new PliBuilder()
                .uid(self.getUid())
                .callsign(title == null || title.isEmpty() ? self.getName() : title)
                .type(self.getCotType())
                .point(p.getLatitude(), p.getLongitude())
                .hae(p.getAltitude());
    }

    @Override
    public double[] simulatorCentre() {
        final PointMapItem self = objects.getSelfMarker();
        final GeoPoint p = self == null ? null : self.getPoint();
        return p == null || !usable(p) ? null : new double[]{p.getLatitude(), p.getLongitude()};
    }

    /** A desktop with no position set sits at 0,0, which must not go out as a real position. */
    private static boolean usable(GeoPoint p) {
        return p.isValid() && !(p.getLatitude() == 0 && p.getLongitude() == 0);
    }

    @Override
    public RadioTransport newSerialTransport(LinkSettings settings) {
        return new SerialPortTransport(serialPort.get(), settings.baudRate);
    }

    @Override
    public void inject(String xml) {
        importer.parseAndImportCot(xml).whenComplete((result, error) -> {
            if (error != null || result != ImportResult.SUCCESS) {
                log.warn("TAKX did not import a CoT event from the radio: {}", error == null ? result : error.toString());
            }
        });
    }

    @Override
    public void onLinkStateChanged() {
        onChange.run();
    }

    @Override
    public void logError(String message, Throwable cause) {
        log.error(message, cause);
    }
}
