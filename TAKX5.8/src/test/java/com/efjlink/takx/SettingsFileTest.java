package com.efjlink.takx;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.framing.FramingMode;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SettingsFileTest {

    @Rule
    public final TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void savesAndLoadsEverySetting() throws IOException {
        final Path f = tmp.getRoot().toPath().resolve("new/folder/takx.properties");
        new SettingsFile(f).save(LinkSettings.builder().transport(LinkSettings.TransportKind.USB_SERIAL)
                .framing(FramingMode.LENGTH_CRC).baudRate(19200).pliIntervalSeconds(60).compress(false)
                .sendChat(false).sendMapData(false).simulatedPeers(5).simulatedRadioGps(true).build(), "COM5");
        final SettingsFile back = new SettingsFile(f).load();
        final LinkSettings s = back.link();
        assertEquals("COM5", back.port());
        assertEquals(LinkSettings.TransportKind.USB_SERIAL, s.transport);
        assertEquals(FramingMode.LENGTH_CRC, s.framing);
        assertEquals(19200, s.baudRate);
        assertEquals(60, s.pliIntervalSeconds);
        assertEquals(5, s.simulatedPeers);
        assertFalse(s.compress || s.sendChat || s.sendMapData);
        assertTrue(s.simulatedRadioGps);
    }

    @Test
    public void missingFileMeansDefaults() throws IOException {
        final SettingsFile s = new SettingsFile(tmp.getRoot().toPath().resolve("none")).load();
        assertEquals(LinkSettings.TransportKind.SIMULATED, s.link().transport);
        assertEquals("", s.port());
    }

    @Test
    public void damagedValuesFallBackOneByOne() throws IOException {
        final Path f = tmp.newFile().toPath();
        Files.write(f, "baud=fast\npliSeconds=1\nsendChat=false\ntransport=TIN_CAN\n".getBytes(StandardCharsets.UTF_8));
        final LinkSettings s = new SettingsFile(f).load().link();
        assertEquals(9600, s.baudRate);
        assertEquals("too small a value is raised to the limit", LinkSettings.MIN_PLI_SECONDS, s.pliIntervalSeconds);
        assertEquals(LinkSettings.TransportKind.SIMULATED, s.transport);
        assertFalse(s.sendChat);
    }
}
