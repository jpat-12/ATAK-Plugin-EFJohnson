package com.efjlink.core.link;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChannelPacerTest {

    @Test
    public void airtimeIncludesKeyUp() {
        final ChannelPacer p = new ChannelPacer(960, 150, 0.5, 0, new Random(1));
        assertEquals(150 + 1000, p.airtimeMillis(960));
        assertEquals(150 + 2, p.airtimeMillis(1)); // rounds up
    }

    @Test
    public void dutyCycleSpacesTransmissions() {
        final ChannelPacer p = new ChannelPacer(1000, 0, 0.25, 0, new Random(1));
        assertTrue(p.mayTransmit(0));
        p.onTransmit(0, 2000); // 2 s on air
        assertFalse(p.mayTransmit(7999));
        assertTrue(p.mayTransmit(8000));
    }

    @Test
    public void startAndEachSendAddJitterWithinTheHoldoff() {
        final ChannelPacer p = new ChannelPacer(1000, 0, 1.0, 400, new Random(9));
        p.start(0);
        assertTrue(p.nextOpportunity() >= 0 && p.nextOpportunity() < 400);
        p.onTransmit(1000, 1000);
        assertTrue(p.nextOpportunity() >= 2000 && p.nextOpportunity() < 2400);
    }

    @Test
    public void holdsOffAfterHearingTraffic() {
        final ChannelPacer p = new ChannelPacer(1000, 0, 1.0, 500, new Random(1));
        p.onReceive(1000);
        assertFalse(p.mayTransmit(1499));
        assertTrue(p.nextOpportunity() >= 1500 && p.nextOpportunity() < 2000);
        assertTrue(p.mayTransmit(2000));
    }
}
