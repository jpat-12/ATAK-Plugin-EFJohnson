package com.efjlink.core.queue;

import com.efjlink.core.cot.MessageClass;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class TxQueueTest {

    @Test
    public void sendsPliThenChatThenMapData() {
        final TxQueue q = new TxQueue(4, 4, 4);
        q.offer("m1", MessageClass.MAP, "m1", 0);
        q.offer("c1", MessageClass.CHAT, "c1", 1);
        q.offer("p1", MessageClass.PLI, "p1", 2);
        q.offer("c2", MessageClass.CHAT, "c2", 3);
        assertEquals("p1", q.poll().uid);
        assertEquals("c1", q.poll().uid);
        assertEquals("c2", q.poll().uid);
        assertEquals("m1", q.poll().uid);
        assertNull(q.poll());
    }

    @Test
    public void newerMessageForSameUidReplacesOlderInPlace() {
        final TxQueue q = new TxQueue(4, 4, 4);
        q.offer("a", MessageClass.MAP, "a-v1", 0);
        q.offer("b", MessageClass.MAP, "b-v1", 1);
        q.offer("a", MessageClass.MAP, "a-v2", 2);
        assertEquals(2, q.size());
        assertEquals(1, q.replaced());
        final OutboundMessage first = q.poll();
        assertEquals("a", first.uid);
        assertEquals("a-v2", first.xml);
    }

    @Test
    public void fullClassDropsItsOldest() {
        final TxQueue q = new TxQueue(1, 2, 2);
        q.offer("a", MessageClass.MAP, "a", 0);
        q.offer("b", MessageClass.MAP, "b", 1);
        q.offer("c", MessageClass.MAP, "c", 2);
        assertEquals(1, q.dropped());
        assertEquals("b", q.poll().uid);
        assertEquals("c", q.poll().uid);
    }
}
