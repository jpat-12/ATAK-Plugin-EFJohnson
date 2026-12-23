package com.efjlink.core.config;

import com.efjlink.core.framing.FramingMode;

/**
 * Everything the operator can change about the link. Values are clamped to safe
 * ranges when built, so a bad stored setting cannot flood the channel.
 */
public final class LinkSettings {

    public enum TransportKind {
        SIMULATED("Simulated radio"),
        USB_SERIAL("USB serial (EF Johnson 5112)");

        private final String title;

        TransportKind(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }

        public static TransportKind fromName(String name) {
            if (name != null) {
                for (TransportKind k : values()) {
                    if (k.name().equals(name)) {
                        return k;
                    }
                }
            }
            return SIMULATED;
        }
    }

    public static final int MIN_PLI_SECONDS = 5;
    public static final int MAX_PLI_SECONDS = 600;
    public static final int[] BAUD_RATES = {4800, 9600, 19200, 38400};

    public final TransportKind transport;
    public final FramingMode framing;
    /** Serial rate between the tablet and the radio. 9600 is the report's assumption, not confirmed. */
    public final int baudRate;
    public final int pliIntervalSeconds;
    public final boolean compress;
    public final boolean sendChat;
    public final boolean sendMapData;
    /** Largest frame payload, after the envelope and compression. */
    public final int maxPayloadBytes;
    /** Payload bytes per second over the air. About 960 at 9600 bps (report section 3.5): an estimate. */
    public final int airBytesPerSecond;
    public final long keyUpMillis;
    public final double dutyCycle;
    public final long rxHoldoffMillis;
    /** Number of fabricated units the simulator puts on the channel. */
    public final int simulatedPeers;
    public final double simulatedLossRate;
    /** Adds one fabricated radio that reports only its own GPS position, as NMEA text. */
    public final boolean simulatedRadioGps;

    private LinkSettings(Builder b) {
        transport = b.transport;
        framing = b.framing;
        baudRate = nearestBaud(b.baudRate);
        pliIntervalSeconds = clamp(b.pliIntervalSeconds, MIN_PLI_SECONDS, MAX_PLI_SECONDS);
        compress = b.compress;
        sendChat = b.sendChat;
        sendMapData = b.sendMapData;
        maxPayloadBytes = clamp(b.maxPayloadBytes, 128, 4096);
        airBytesPerSecond = clamp(b.airBytesPerSecond, 100, 4800);
        keyUpMillis = Math.max(0, Math.min(2000, b.keyUpMillis));
        dutyCycle = Math.max(0.05, Math.min(1.0, b.dutyCycle));
        rxHoldoffMillis = Math.max(0, Math.min(10000, b.rxHoldoffMillis));
        simulatedPeers = clamp(b.simulatedPeers, 0, 10);
        simulatedLossRate = Math.max(0, Math.min(0.9, b.simulatedLossRate));
        simulatedRadioGps = b.simulatedRadioGps;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int nearestBaud(int v) {
        int best = BAUD_RATES[0];
        for (int b : BAUD_RATES) {
            if (Math.abs(b - v) < Math.abs(best - v)) {
                best = b;
            }
        }
        return best;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        final Builder b = new Builder();
        b.transport = transport;
        b.framing = framing;
        b.baudRate = baudRate;
        b.pliIntervalSeconds = pliIntervalSeconds;
        b.compress = compress;
        b.sendChat = sendChat;
        b.sendMapData = sendMapData;
        b.maxPayloadBytes = maxPayloadBytes;
        b.airBytesPerSecond = airBytesPerSecond;
        b.keyUpMillis = keyUpMillis;
        b.dutyCycle = dutyCycle;
        b.rxHoldoffMillis = rxHoldoffMillis;
        b.simulatedPeers = simulatedPeers;
        b.simulatedLossRate = simulatedLossRate;
        b.simulatedRadioGps = simulatedRadioGps;
        return b;
    }

    public static LinkSettings defaults() {
        return builder().build();
    }

    public static final class Builder {
        private TransportKind transport = TransportKind.SIMULATED;
        private FramingMode framing = FramingMode.SLIP;
        private int baudRate = 9600;
        private int pliIntervalSeconds = 30;
        private boolean compress = true;
        private boolean sendChat = true;
        private boolean sendMapData = true;
        private int maxPayloadBytes = 1024;
        private int airBytesPerSecond = 960;
        private long keyUpMillis = 150;
        private double dutyCycle = 0.5;
        private long rxHoldoffMillis = 750;
        private int simulatedPeers = 3;
        private double simulatedLossRate = 0.05;
        private boolean simulatedRadioGps;

        public Builder transport(TransportKind v) {
            transport = v == null ? TransportKind.SIMULATED : v;
            return this;
        }

        public Builder framing(FramingMode v) {
            framing = v == null ? FramingMode.SLIP : v;
            return this;
        }

        public Builder baudRate(int v) {
            baudRate = v;
            return this;
        }

        public Builder pliIntervalSeconds(int v) {
            pliIntervalSeconds = v;
            return this;
        }

        public Builder compress(boolean v) {
            compress = v;
            return this;
        }

        public Builder sendChat(boolean v) {
            sendChat = v;
            return this;
        }

        public Builder sendMapData(boolean v) {
            sendMapData = v;
            return this;
        }

        public Builder maxPayloadBytes(int v) {
            maxPayloadBytes = v;
            return this;
        }

        public Builder airBytesPerSecond(int v) {
            airBytesPerSecond = v;
            return this;
        }

        public Builder keyUpMillis(long v) {
            keyUpMillis = v;
            return this;
        }

        public Builder dutyCycle(double v) {
            dutyCycle = v;
            return this;
        }

        public Builder rxHoldoffMillis(long v) {
            rxHoldoffMillis = v;
            return this;
        }

        public Builder simulatedRadioGps(boolean v) {
            simulatedRadioGps = v;
            return this;
        }

        public Builder simulatedPeers(int v) {
            simulatedPeers = v;
            return this;
        }

        public Builder simulatedLossRate(double v) {
            simulatedLossRate = v;
            return this;
        }

        public LinkSettings build() {
            return new LinkSettings(this);
        }
    }
}
