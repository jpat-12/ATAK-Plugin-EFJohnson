package com.efjlink.core.link;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.cot.CotInfo;
import com.efjlink.core.cot.PliBuilder;
import com.efjlink.core.framing.FrameDecoder;
import com.efjlink.core.framing.FramingMode;
import com.efjlink.core.radio.RadioTransport;
import com.efjlink.core.sim.SyntheticNmea;
import com.efjlink.core.wire.Envelope;

import org.junit.After;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The session both plugins run, on its real worker thread. All CoT is fabricated. */
public class LinkSessionTest implements LinkSession.Host {

    private static final class FakeSerial implements RadioTransport {
        final List<String> sent = new CopyOnWriteArrayList<>();
        volatile Listener listener;
        volatile State state = State.DISCONNECTED;
        private final FrameDecoder decoder = FramingMode.SLIP.codec(1024).newDecoder(new com.efjlink.core.framing.FrameSink() {
            @Override
            public void onFrame(byte[] payload) {
                try {
                    sent.add(Envelope.unwrap(payload));
                } catch (com.efjlink.core.wire.WireException e) {
                    throw new AssertionError(e);
                }
            }

            @Override
            public void onFrameError(String reason) {
                throw new AssertionError(reason);
            }
        });

        @Override
        public void open(Listener l) {
            listener = l;
            state = State.CONNECTED;
            l.onStateChanged(state, "fake");
        }

        @Override
        public boolean write(byte[] data) {
            decoder.accept(data, 0, data.length);
            return true;
        }

        @Override
        public void close() {
            state = State.DISCONNECTED;
        }

        @Override
        public State state() {
            return state;
        }

        @Override
        public String describe() {
            return "fake";
        }
    }

    private final FakeSerial serial = new FakeSerial();
    private final List<String> injected = new CopyOnWriteArrayList<>();
    private final List<Throwable> errors = new CopyOnWriteArrayList<>();
    private volatile boolean hasFix = true;
    private LinkSession session;

    private LinkSession session(LinkSettings.Builder b) {
        session = new LinkSession(this, b.build(), new Random(1));
        return session;
    }

    @After
    public void tearDown() {
        if (session != null) {
            session.stop();
        }
        assertEquals(errors.toString(), 0, errors.size());
    }

    private static LinkSettings.Builder serialSettings() {
        return LinkSettings.builder().transport(LinkSettings.TransportKind.USB_SERIAL).dutyCycle(1);
    }

    private static void await(String what, BooleanSupplier done) throws InterruptedException {
        for (int i = 0; i < 400; i++) {
            if (done.getAsBoolean()) {
                return;
            }
            Thread.sleep(25);
        }
        throw new AssertionError("timed out waiting for " + what);
    }

    private static String event(String uid, String type) {
        return "<event version=\"2.0\" uid=\"" + uid + "\" type=\"" + type + "\" time=\"t\"><detail><takv os=\"1\"/>"
                + "<remarks>synthetic</remarks></detail></event>";
    }

    private boolean sent(String uid) {
        return serial.sent.stream().anyMatch(x -> uid.equals(CotInfo.parse(x).uid));
    }

    @Test
    public void sendsOwnPositionAndCopiesOfWhatTheUserSends() throws Exception {
        final LinkSession s = session(serialSettings());
        s.sendCopy(event("before-start", "a-u-G"));
        s.start();
        await("own position", () -> sent("me"));
        s.sendCopy(event("me", "a-f-G-U-C"));
        s.sendCopy(event("chat-1", "b-t-f"));
        await("chat", () -> sent("chat-1"));
        assertFalse("sent before the link started", sent("before-start"));
        assertEquals("the client's own full PLI must not go out too", 1,
                serial.sent.stream().filter(x -> "me".equals(CotInfo.parse(x).uid)).count());
        assertFalse(serial.sent.get(1).contains("takv"));
    }

    @Test
    public void leavesOutWhatTheSettingsTurnOff() throws Exception {
        hasFix = false;
        final LinkSession s = session(serialSettings().sendChat(false));
        s.start();
        s.sendCopy(event("chat-1", "b-t-f"));
        s.sendCopy(event("marker-1", "a-u-G"));
        await("marker", () -> sent("marker-1"));
        assertEquals(1, serial.sent.size());
    }

    @Test
    public void aRadioGpsPositionReachesTheMap() throws Exception {
        final LinkSession s = session(serialSettings());
        s.start();
        await("connection", () -> serial.listener != null);
        final byte[] b = SyntheticNmea.rmc("7001234", 10.5, 20.25, 0).getBytes(StandardCharsets.US_ASCII);
        serial.listener.onBytes(b, 0, b.length);
        assertEquals("efjlink-p25-7001234", CotInfo.parse(injected.get(0)).uid);
    }

    @Test
    public void startsStopsAndRestartsWithNewSettings() throws Exception {
        final LinkSession s = session(LinkSettings.builder().simulatedPeers(1));
        assertNull(s.stats());
        s.start();
        s.start();
        await("simulated radio", () -> s.transportState() == RadioTransport.State.CONNECTED);
        assertTrue(s.peersSummary().startsWith("1 simulated unit,"));
        s.updateSettings(s.settings().toBuilder().transport(LinkSettings.TransportKind.USB_SERIAL).build());
        await("serial radio", () -> "fake".equals(s.transportDetail()));
        assertNull(s.peersSummary());
        s.stop();
        s.stop();
        assertFalse(s.isRunning());
        assertEquals("Stopped", s.transportDetail());
        assertEquals(RadioTransport.State.DISCONNECTED, serial.state);
    }

    // --- LinkSession.Host ---

    @Override
    public String selfUid() {
        return "me";
    }

    @Override
    public PliBuilder selfPosition() {
        return hasFix ? new PliBuilder().uid("me").callsign("ME").point(10, 20) : null;
    }

    @Override
    public double[] simulatorCentre() {
        return new double[]{10, 20};
    }

    @Override
    public RadioTransport newSerialTransport(LinkSettings settings) {
        return serial;
    }

    @Override
    public void inject(String xml) {
        injected.add(xml);
    }

    @Override
    public void onLinkStateChanged() {
        // The tests poll instead.
    }

    @Override
    public void logError(String message, Throwable cause) {
        errors.add(cause);
    }
}
