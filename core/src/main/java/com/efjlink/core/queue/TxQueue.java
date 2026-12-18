package com.efjlink.core.queue;

import com.efjlink.core.cot.MessageClass;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Messages waiting to go out, highest class first (PLI, then chat, then map data)
 * and oldest first within a class.
 *
 * <p>A newer message for a uid already waiting replaces the older one in place:
 * only the latest position, or the latest version of a marker, is worth airtime.
 * Chat is never replaced, because each chat message has its own uid anyway.
 * Each class has a cap; when it is full the oldest waiting message of that class
 * is dropped.
 */
public final class TxQueue {

    private final Map<MessageClass, LinkedHashMap<String, OutboundMessage>> byClass =
            new EnumMap<>(MessageClass.class);
    private final Map<MessageClass, Integer> caps = new EnumMap<>(MessageClass.class);
    private long sequence;
    private long dropped;
    private long replaced;

    public TxQueue(int pliCap, int chatCap, int mapCap) {
        for (MessageClass c : MessageClass.values()) {
            byClass.put(c, new LinkedHashMap<>());
        }
        caps.put(MessageClass.PLI, positive(pliCap));
        caps.put(MessageClass.CHAT, positive(chatCap));
        caps.put(MessageClass.MAP, positive(mapCap));
    }

    private static int positive(int v) {
        if (v < 1) {
            throw new IllegalArgumentException("queue caps must be positive");
        }
        return v;
    }

    public synchronized void offer(String uid, MessageClass messageClass, String xml, long now) {
        final LinkedHashMap<String, OutboundMessage> q = byClass.get(messageClass);
        final OutboundMessage msg = new OutboundMessage(uid, messageClass, xml, now, sequence++);
        final OutboundMessage old = q.get(uid);
        if (old != null) {
            // put() on an existing key keeps the original position in a LinkedHashMap.
            q.put(uid, msg);
            replaced++;
            return;
        }
        if (q.size() >= caps.get(messageClass)) {
            final Iterator<String> it = q.keySet().iterator();
            it.next();
            it.remove();
            dropped++;
        }
        q.put(uid, msg);
    }

    /** Removes and returns the next message, or {@code null} if nothing is waiting. */
    public synchronized OutboundMessage poll() {
        for (MessageClass c : MessageClass.values()) {
            final LinkedHashMap<String, OutboundMessage> q = byClass.get(c);
            if (!q.isEmpty()) {
                final Iterator<OutboundMessage> it = q.values().iterator();
                final OutboundMessage m = it.next();
                it.remove();
                return m;
            }
        }
        return null;
    }

    public synchronized int size() {
        int n = 0;
        for (LinkedHashMap<String, OutboundMessage> q : byClass.values()) {
            n += q.size();
        }
        return n;
    }

    public synchronized int size(MessageClass c) {
        return byClass.get(c).size();
    }

    public synchronized long dropped() {
        return dropped;
    }

    public synchronized long replaced() {
        return replaced;
    }

    public synchronized List<OutboundMessage> snapshot() {
        final List<OutboundMessage> all = new ArrayList<>();
        for (MessageClass c : MessageClass.values()) {
            all.addAll(byClass.get(c).values());
        }
        return all;
    }

    public synchronized void clear() {
        for (LinkedHashMap<String, OutboundMessage> q : byClass.values()) {
            q.clear();
        }
    }
}
