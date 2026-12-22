package com.efjlink.core.link;

/** Counters for the status screen. A snapshot: the link hands out a fresh copy each time. */
public final class LinkStats {

    public long framesSent;
    public long bytesSent;
    public long framesReceived;
    public long bytesReceived;
    /** Positions reported by radios' own GPS receivers. Also counted in {@link #framesReceived}. */
    public long radioPositions;
    /** GPS reports from radios that had no satellite fix. */
    public long radioNoFix;
    /** Frames that failed framing, envelope or CoT checks. */
    public long receiveErrors;
    /** Frames that arrived twice, or our own messages heard back. */
    public long duplicates;
    /** Messages dropped before sending: too big, or pushed out of a full queue. */
    public long dropped;
    public long airtimeMillis;
    public long lastReceivedAt;
    public long lastSentAt;
    public int queueDepth;
    public String lastError;

    LinkStats copy() {
        final LinkStats s = new LinkStats();
        s.framesSent = framesSent;
        s.bytesSent = bytesSent;
        s.framesReceived = framesReceived;
        s.bytesReceived = bytesReceived;
        s.radioPositions = radioPositions;
        s.radioNoFix = radioNoFix;
        s.receiveErrors = receiveErrors;
        s.duplicates = duplicates;
        s.dropped = dropped;
        s.airtimeMillis = airtimeMillis;
        s.lastReceivedAt = lastReceivedAt;
        s.lastSentAt = lastSentAt;
        s.queueDepth = queueDepth;
        s.lastError = lastError;
        return s;
    }
}
