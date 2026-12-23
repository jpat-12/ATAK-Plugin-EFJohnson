package com.efjlink.takx;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.cot.CotInfo;
import com.efjlink.core.cot.PliBuilder;
import com.efjlink.core.link.LinkSession;
import com.efjlink.core.radio.RadioTransport;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Drives the real panel and session with the simulated radio, without TAKX or a display. */
public class EfjLinkPanelTest implements LinkSession.Host {

    @Rule
    public final TemporaryFolder tmp = new TemporaryFolder();

    private final List<String> injected = new CopyOnWriteArrayList<>();

    private static AbstractButton button(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton && text.equals(((AbstractButton) c).getText())) {
                return (AbstractButton) c;
            }
            final AbstractButton found = c instanceof Container ? button((Container) c, text) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Test
    public void startsTheSimulatorAndSavesSettings() throws Exception {
        final File file = new File(tmp.getRoot(), "takx.properties");
        final SettingsFile settings = new SettingsFile(file.toPath());
        settings.save(LinkSettings.builder().pliIntervalSeconds(5).simulatedPeers(3).simulatedLossRate(0).build(), "");
        final LinkSession session = new LinkSession(this, settings.link(), new Random(3));
        final EfjLinkPanel[] panel = new EfjLinkPanel[1];
        SwingUtilities.invokeAndWait(() -> {
            panel[0] = new EfjLinkPanel(session, settings, () -> new ArrayList<>(List.of("COM5")));
            button(panel[0], "Add a radio that sends only its own GPS position").doClick(0);
        });
        assertTrue(new SettingsFile(file.toPath()).load().link().simulatedRadioGps);

        SwingUtilities.invokeAndWait(() -> button(panel[0], "Start link").doClick(0));
        assertTrue(session.isRunning());
        for (int i = 0; i < 400 && !heardBothKinds(); i++) {
            Thread.sleep(50);
        }
        assertTrue("heard " + injected, heardBothKinds());
        SwingUtilities.invokeAndWait(() -> {
            panel[0].refresh();
            screenshot(panel[0]);
            button(panel[0], "Stop link").doClick(0);
            panel[0].dispose();
        });
        assertFalse(session.isRunning());
    }

    private boolean heardBothKinds() {
        boolean unit = false;
        boolean gps = false;
        for (String x : injected) {
            final String uid = CotInfo.parse(x).uid;
            unit |= uid.startsWith("efjlink-sim-");
            gps |= uid.startsWith("efjlink-p25-");
        }
        return unit && gps;
    }

    @Test
    public void statusTextBeforeTheFirstStart() {
        assertEquals("Press Start link to begin.", EfjLinkPanel.describe(null, null, 0));
    }

    /** With -Pscreenshot=file.png, writes the panel as an image for pull requests. */
    private static void screenshot(EfjLinkPanel p) {
        final String out = System.getProperty("efjlink.screenshot", "");
        if (out.isEmpty()) {
            return;
        }
        p.setSize(p.getPreferredSize());
        // Text areas only know their wrapped height after a first layout.
        for (int i = 0; i < 3; i++) {
            layout(p);
        }
        final BufferedImage img = new BufferedImage(p.getWidth() * 2, p.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = img.createGraphics();
        g.scale(2, 2);
        p.printAll(g);
        g.dispose();
        try {
            ImageIO.write(img, "png", new File(out));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void layout(Component c) {
        if (c instanceof Container) {
            c.invalidate();
            ((Container) c).doLayout();
            for (Component k : ((Container) c).getComponents()) {
                layout(k);
            }
        }
    }

    // --- LinkSession.Host ---

    @Override
    public String selfUid() {
        return "me";
    }

    @Override
    public PliBuilder selfPosition() {
        return new PliBuilder().uid("me").callsign("ME").point(10, 20);
    }

    @Override
    public double[] simulatorCentre() {
        return new double[]{10, 20};
    }

    @Override
    public RadioTransport newSerialTransport(LinkSettings settings) {
        throw new AssertionError("the simulator must not open a serial port");
    }

    @Override
    public void inject(String xml) {
        injected.add(xml);
    }

    @Override
    public void onLinkStateChanged() {
        // The panel's own timer covers this test.
    }

    @Override
    public void logError(String message, Throwable cause) {
        throw new AssertionError(message, cause);
    }
}
