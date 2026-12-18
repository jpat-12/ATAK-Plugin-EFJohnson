package com.efjlink.core.link;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.cot.CotInfo;
import com.efjlink.core.cot.MessageClass;
import com.efjlink.core.framing.FrameCodec;
import com.efjlink.core.framing.FrameDecoder;
import com.efjlink.core.framing.FrameSink;
import com.efjlink.core.queue.OutboundMessage;
import com.efjlink.core.queue.TxQueue;
import com.efjlink.core.radio.RadioTransport;
import com.efjlink.core.wire.Envelope;
import com.efjlink.core.wire.WireException;

import java.util.Random;

/**
 * Moves CoT between ATAK and one radio.
 *
 * <p>Out: {@link #submit} queues a message; {@link #pump} sends the next one when
 * the {@link ChannelPacer} allows, wrapped in the {@link Envelope} and framed by
 * the {@link FrameCodec}. In: bytes from the transport are deframed, unwrapped,
 * checked with {@link CotInfo}, de-duplicated, and handed to the {@link Listener}.
 * Our own messages heard back, and anything already seen, are dropped.
 */
public final class RadioLink implements RadioTransport.Listener, FrameSink {

    public interface Listener {
        /** A CoT event received over the air, already checked. Called on the transport's thread. */
        void onCotReceived(String xml, CotInfo info);

        void onTransportState(RadioTransport.State state, String detail);
    }

    private static final long DEDUPE_TTL_MILLIS = 10 * 60 * 1000L;

    private final RadioTransport transport;
    private final FrameCodec codec;
    private final FrameDecoder decoder;
    private final ChannelPacer pacer;
    private final Scheduler scheduler;
    private final Listener listener;
    private final boolean compress;
    private final String selfUid;
    private final TxQueue queue = new TxQueue(16, 32, 64);
    private final RecentKeys recent = new RecentKeys(DEDUPE_TTL_MILLIS, 2048);
    private final LinkStats stats = new LinkStats();
    private volatile boolean open;

    public RadioLink(RadioTransport transport, LinkSettings settings, Scheduler scheduler,
                     Random random, String selfUid, Listener listener) {
        this.transport = transport;
        this.codec = settings.framing.codec(settings.maxPayloadBytes);
        this.decoder = codec.newDecoder(this);
        this.pacer = new ChannelPacer(settings.airBytesPerSecond, settings.keyUpMillis,
                settings.dutyCycle, settings.rxHoldoffMillis, random);
        this.scheduler = scheduler;
        this.listener = listener;
        this.compress = settings.compress;
        this.selfUid = selfUid;
    }

    public void open() {
        open = true;
        decoder.reset();
        pacer.start(scheduler.now());
        transport.open(this);
    }

    public void close() {
        open = false;
        transport.close();
        queue.clear();
    }

    public boolean isOpen() {
        return open;
    }

    public RadioTransport transport() {
        return transport;
    }

    /** Queues a CoT event for the air. Returns false if it is not valid CoT. */
    public boolean submit(String xml, MessageClass messageClass) {
        final CotInfo info = CotInfo.parse(xml);
        if (info == null) {
            return false;
        }
        // Remember it, so hearing it back from another station is not re-injected.
        recent.seenBefore(info.dedupeKey(), scheduler.now());
        queue.offer(info.uid, messageClass, xml, scheduler.now());
        return true;
    }

    /** Sends at most one queued message if the channel rules allow. Call it often. */
    public void pump() {
        if (!open || transport.state() != RadioTransport.State.CONNECTED) {
            return;
        }
        final long now = scheduler.now();
        if (!pacer.mayTransmit(now)) {
            return;
        }
        final OutboundMessage msg = queue.poll();
        if (msg == null) {
            return;
        }
        final byte[] wrapped = Envelope.wrap(msg.xml, compress);
        if (wrapped.length > codec.maxPayload()) {
            synchronized (stats) {
                stats.dropped++;
                stats.lastError = msg.messageClass.title() + " message of " + wrapped.length
                        + " bytes is over the " + codec.maxPayload() + "-byte limit";
            }
            return;
        }
        final byte[] frame = codec.encode(wrapped);
        if (!transport.write(frame)) {
            synchronized (stats) {
                stats.lastError = "Write to radio failed";
            }
            return;
        }
        pacer.onTransmit(now, frame.length);
        synchronized (stats) {
            stats.framesSent++;
            stats.bytesSent += frame.length;
            stats.airtimeMillis += pacer.airtimeMillis(frame.length);
            stats.lastSentAt = now;
        }
    }

    /** When {@link #pump} could next send, for scheduling the next call. */
    public long nextSendOpportunity() {
        return pacer.nextOpportunity();
    }

    public LinkStats stats() {
        synchronized (stats) {
            final LinkStats s = stats.copy();
            s.queueDepth = queue.size();
            s.dropped += queue.dropped();
            return s;
        }
    }

    // --- RadioTransport.Listener ---

    @Override
    public void onBytes(byte[] buf, int off, int len) {
        synchronized (stats) {
            stats.bytesReceived += len;
        }
        decoder.accept(buf, off, len);
    }

    @Override
    public void onStateChanged(RadioTransport.State state, String detail) {
        if (state != RadioTransport.State.CONNECTED) {
            decoder.reset();
        }
        listener.onTransportState(state, detail);
    }

    // --- FrameSink ---

    @Override
    public void onFrame(byte[] payload) {
        final long now = scheduler.now();
        pacer.onReceive(now);
        final String xml;
        try {
            xml = Envelope.unwrap(payload);
        } catch (WireException e) {
            receiveError(e.getMessage());
            return;
        }
        final CotInfo info = CotInfo.parse(xml);
        if (info == null) {
            receiveError("not a CoT event");
            return;
        }
        if (info.uid.equals(selfUid) || recent.seenBefore(info.dedupeKey(), now)) {
            synchronized (stats) {
                stats.duplicates++;
            }
            return;
        }
        synchronized (stats) {
            stats.framesReceived++;
            stats.lastReceivedAt = now;
        }
        listener.onCotReceived(xml, info);
    }

    @Override
    public void onFrameError(String reason) {
        pacer.onReceive(scheduler.now());
        receiveError(reason);
    }

    private void receiveError(String reason) {
        synchronized (stats) {
            stats.receiveErrors++;
            stats.lastError = "Receive: " + reason;
        }
    }
}
