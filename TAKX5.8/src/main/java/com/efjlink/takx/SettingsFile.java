package com.efjlink.takx;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.framing.FramingMode;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/** Link settings and the chosen serial port, in a small file in the user's home folder. No secrets go in it. */
final class SettingsFile {

    private final Path file;
    private LinkSettings link = LinkSettings.defaults();
    private String port = "";

    SettingsFile(Path file) {
        this.file = file;
    }

    static Path defaultPath() {
        return Paths.get(System.getProperty("user.home", "."), ".efjlink", "takx.properties");
    }

    LinkSettings link() {
        return link;
    }

    /** System name of the serial port, such as COM5 or /dev/ttyUSB0; "" means the first USB one found. */
    String port() {
        return port;
    }

    /** Reads the file. Missing or damaged values fall back to the defaults, one by one. */
    SettingsFile load() throws IOException {
        if (!Files.isRegularFile(file)) {
            return this;
        }
        final Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            p.load(in);
        } catch (IllegalArgumentException e) {
            throw new IOException("damaged settings file " + file, e);
        }
        final LinkSettings d = LinkSettings.defaults();
        port = p.getProperty("port", "");
        link = LinkSettings.builder()
                .transport(LinkSettings.TransportKind.fromName(p.getProperty("transport")))
                .framing(FramingMode.fromName(p.getProperty("framing")))
                .baudRate(number(p, "baud", d.baudRate))
                .pliIntervalSeconds(number(p, "pliSeconds", d.pliIntervalSeconds))
                .compress(flag(p, "compress", d.compress))
                .sendChat(flag(p, "sendChat", d.sendChat))
                .sendMapData(flag(p, "sendMap", d.sendMapData))
                .simulatedPeers(number(p, "simPeers", d.simulatedPeers))
                .simulatedRadioGps(flag(p, "simRadioGps", d.simulatedRadioGps))
                .build();
        return this;
    }

    void save(LinkSettings s, String serialPort) throws IOException {
        link = s;
        port = serialPort;
        final Properties p = new Properties();
        p.setProperty("port", serialPort);
        p.setProperty("transport", s.transport.name());
        p.setProperty("framing", s.framing.name());
        p.setProperty("baud", String.valueOf(s.baudRate));
        p.setProperty("pliSeconds", String.valueOf(s.pliIntervalSeconds));
        p.setProperty("compress", String.valueOf(s.compress));
        p.setProperty("sendChat", String.valueOf(s.sendChat));
        p.setProperty("sendMap", String.valueOf(s.sendMapData));
        p.setProperty("simPeers", String.valueOf(s.simulatedPeers));
        p.setProperty("simRadioGps", String.valueOf(s.simulatedRadioGps));
        Files.createDirectories(file.toAbsolutePath().getParent());
        try (OutputStream out = Files.newOutputStream(file)) {
            p.store(out, "EFJ P25 Link for TAKX");
        }
    }

    private static int number(Properties p, String key, int fallback) {
        try {
            return Integer.parseInt(p.getProperty(key, "").trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean flag(Properties p, String key, boolean fallback) {
        final String v = p.getProperty(key);
        return v == null ? fallback : Boolean.parseBoolean(v.trim());
    }
}
