package com.efjlink.core.queue;

import com.efjlink.core.cot.MessageClass;

/** One CoT message waiting for the channel. */
public final class OutboundMessage {

    public final String uid;
    public final MessageClass messageClass;
    public final String xml;
    public final long queuedAt;
    final long sequence;

    OutboundMessage(String uid, MessageClass messageClass, String xml, long queuedAt, long sequence) {
        this.uid = uid;
        this.messageClass = messageClass;
        this.xml = xml;
        this.queuedAt = queuedAt;
        this.sequence = sequence;
    }
}
