package com.efjlink.core.link;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Keys seen in the last few minutes, used to drop duplicate and echoed messages. */
final class RecentKeys {

    private final LinkedHashMap<String, Long> seen = new LinkedHashMap<>();
    private final long ttlMillis;
    private final int maxEntries;

    RecentKeys(long ttlMillis, int maxEntries) {
        this.ttlMillis = ttlMillis;
        this.maxEntries = maxEntries;
    }

    /** Records the key; returns true if it was already there and still fresh. */
    synchronized boolean seenBefore(String key, long now) {
        expire(now);
        final Long at = seen.get(key);
        if (at != null) {
            return true;
        }
        seen.put(key, now);
        if (seen.size() > maxEntries) {
            final Iterator<String> it = seen.keySet().iterator();
            it.next();
            it.remove();
        }
        return false;
    }

    private void expire(long now) {
        final Iterator<Map.Entry<String, Long>> it = seen.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue() > ttlMillis) {
                it.remove();
            } else {
                break;
            }
        }
    }
}
