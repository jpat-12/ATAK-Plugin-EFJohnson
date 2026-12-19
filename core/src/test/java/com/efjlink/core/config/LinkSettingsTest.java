package com.efjlink.core.config;

import com.efjlink.core.framing.FramingMode;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class LinkSettingsTest {

    @Test
    public void defaultsMatchTheReport() {
        final LinkSettings s = LinkSettings.defaults();
        assertEquals(LinkSettings.TransportKind.SIMULATED, s.transport);
        assertEquals(FramingMode.SLIP, s.framing);
        assertEquals(9600, s.baudRate);
        assertEquals(30, s.pliIntervalSeconds);
        assertEquals(960, s.airBytesPerSecond);
    }

    @Test
    public void clampsUnsafeValues() {
        final LinkSettings s = LinkSettings.builder().pliIntervalSeconds(1).dutyCycle(5).baudRate(10000)
                .simulatedPeers(99).maxPayloadBytes(1).build();
        assertEquals(LinkSettings.MIN_PLI_SECONDS, s.pliIntervalSeconds);
        assertEquals(1.0, s.dutyCycle, 0);
        assertEquals(9600, s.baudRate);
        assertEquals(10, s.simulatedPeers);
        assertEquals(128, s.maxPayloadBytes);
    }

    @Test
    public void unknownStoredNamesFallBackToDefaults() {
        assertEquals(FramingMode.SLIP, FramingMode.fromName("KISS"));
        assertEquals(LinkSettings.TransportKind.SIMULATED, LinkSettings.TransportKind.fromName(null));
        assertEquals(FramingMode.LENGTH_CRC, FramingMode.fromName("LENGTH_CRC"));
    }
}
