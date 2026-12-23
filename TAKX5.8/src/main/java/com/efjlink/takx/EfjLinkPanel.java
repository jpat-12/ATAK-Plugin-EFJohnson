package com.efjlink.takx;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.framing.FramingMode;
import com.efjlink.core.link.LinkSession;
import com.efjlink.core.link.LinkStats;
import com.efjlink.core.radio.RadioTransport;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** The docked panel: the same status and settings as the ATAK pane. Colours for fields come from TAKX's theme. */
final class EfjLinkPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final Color UP = new Color(0x2E7D32);
    private static final Color WAIT = new Color(0x8A5A00);
    private static final Color DOWN = new Color(0xB3261E);
    private static final Color IDLE = new Color(0x4A4F55);
    private static final Integer[] PLI_CHOICES = {10, 15, 30, 60, 120};
    private static final Integer[] PEER_CHOICES = {0, 1, 3, 5};
    private static final String FIRST_USB = "";

    private final transient LinkSession session;
    private final transient SettingsFile settings;
    private final JLabel banner = new JLabel();
    private final JTextArea stats = text("");
    private final JButton startStop = new JButton();
    private final JPanel form = new Form();
    private final Timer refresher = new Timer(1000, e -> refresh());
    private int row;

    EfjLinkPanel(LinkSession session, SettingsFile settings, Supplier<List<String>> ports) {
        super(new BorderLayout());
        this.session = session;
        this.settings = settings;

        banner.setOpaque(true);
        banner.setForeground(Color.WHITE);
        banner.setFont(banner.getFont().deriveFont(Font.BOLD, 14f));
        banner.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        startStop.addActionListener(e -> {
            if (session.isRunning()) {
                session.stop();
            } else {
                session.start();
            }
            refresh();
        });

        form.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        wide(text("Development build. The radio's serial data format is not confirmed, so a real 5112 is untested. "
                + "Everything sent goes to every radio on the channel, not encrypted unless the channel is."));
        wide(banner);
        wide(stats);
        wide(startStop);

        heading("Radio");
        final LinkSettings s = settings.link();
        choice("Connection", LinkSettings.TransportKind.values(), s.transport,
                k -> k == LinkSettings.TransportKind.USB_SERIAL ? "Serial port (EF Johnson 5112)" : k.title(),
                (b, v) -> b.transport(v));
        ports(ports.get());
        choice("Serial speed", boxed(LinkSettings.BAUD_RATES), s.baudRate, String::valueOf, (b, v) -> b.baudRate(v));
        choice("Serial framing", FramingMode.values(), s.framing, FramingMode::title, (b, v) -> b.framing(v));

        heading("What to send");
        choice("Own position", PLI_CHOICES, s.pliIntervalSeconds, v -> "Every " + v + " seconds",
                (b, v) -> b.pliIntervalSeconds(v));
        check("Send chat", s.sendChat, (b, v) -> b.sendChat(v));
        check("Send map items (markers, shapes, routes)", s.sendMapData, (b, v) -> b.sendMapData(v));
        check("Compress messages (gzip)", s.compress, (b, v) -> b.compress(v));

        heading("Simulator");
        choice("Simulated units", PEER_CHOICES, s.simulatedPeers, String::valueOf, (b, v) -> b.simulatedPeers(v));
        check("Add a radio that sends only its own GPS position", s.simulatedRadioGps,
                (b, v) -> b.simulatedRadioGps(v));

        final GridBagConstraints fill = new GridBagConstraints();
        fill.gridy = row;
        fill.weighty = 1;
        form.add(Box.createGlue(), fill);
        final JScrollPane scroll = new JScrollPane(form, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        add(scroll, BorderLayout.CENTER);
        setPreferredSize(new Dimension(380, 720));
        refresh();
        refresher.start();
    }

    void dispose() {
        refresher.stop();
    }

    /** Safe from any thread. */
    void refreshLater() {
        SwingUtilities.invokeLater(this::refresh);
    }

    void refresh() {
        final boolean running = session.isRunning();
        final RadioTransport.State state = session.transportState();
        banner.setText(running ? session.transportDetail() : "Link stopped");
        banner.setBackground(!running ? IDLE : state == RadioTransport.State.CONNECTED ? UP
                : state == RadioTransport.State.ERROR ? DOWN : WAIT);
        startStop.setText(running ? "Stop link" : "Start link");
        stats.setText(describe(session.stats(), session.peersSummary(), System.currentTimeMillis()));
    }

    static String describe(LinkStats s, String peers, long now) {
        if (s == null) {
            return "Press Start link to begin.";
        }
        final StringBuilder b = new StringBuilder();
        b.append(String.format(Locale.US, "Sent %d messages (%s, %.1f s on air)%n", s.framesSent,
                bytes(s.bytesSent), s.airtimeMillis / 1000.0));
        b.append(String.format(Locale.US, "Received %d messages (%s)%n", s.framesReceived, bytes(s.bytesReceived)));
        if (s.radioPositions > 0 || s.radioNoFix > 0) {
            b.append(String.format(Locale.US, "Radio GPS positions %d, no satellite fix %d%n",
                    s.radioPositions, s.radioNoFix));
        }
        b.append(String.format(Locale.US, "Waiting to send: %d%n", s.queueDepth));
        b.append("Last heard: ").append(s.lastReceivedAt == 0 ? "nothing yet"
                : Math.max(0, (now - s.lastReceivedAt) / 1000) + " s ago");
        if (s.receiveErrors > 0 || s.dropped > 0) {
            b.append(String.format(Locale.US, "%nBad frames %d, dropped %d, duplicates %d",
                    s.receiveErrors, s.dropped, s.duplicates));
        }
        if (s.lastError != null) {
            b.append(String.format("%nLast problem: %s", s.lastError));
        }
        if (peers != null) {
            b.append(String.format("%nSimulator: %s", peers));
        }
        return b.toString();
    }

    private static String bytes(long n) {
        return n < 10_000 ? n + " B" : String.format(Locale.US, "%.1f kB", n / 1000.0);
    }

    /** As wide as the panel, so long text wraps instead of running under the scroll bar. */
    private static final class Form extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        Form() {
            super(new GridBagLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return visible.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    // --- form building ---

    private interface Change<T> {
        LinkSettings.Builder apply(LinkSettings.Builder b, T value);
    }

    private void apply(LinkSettings s, String port) {
        try {
            settings.save(s, port);
        } catch (IOException e) {
            stats.setText("Could not save the settings: " + e.getMessage());
        }
        session.updateSettings(s);
        refresh();
    }

    private <T> void choice(String label, T[] values, T selected, Function<T, String> title, Change<T> change) {
        final JComboBox<T> box = combo(values, selected, title);
        box.addActionListener(e -> apply(
                change.apply(settings.link().toBuilder(), box.getItemAt(box.getSelectedIndex())).build(),
                settings.port()));
        field(label, box);
    }

    private void ports(List<String> found) {
        final String saved = settings.port();
        if (!found.contains(FIRST_USB)) {
            found.add(0, FIRST_USB);
        }
        if (!found.contains(saved)) {
            found.add(saved); // keep the choice visible while the adapter is unplugged
        }
        final JComboBox<String> box = combo(found.toArray(new String[0]), saved,
                p -> p.isEmpty() ? "First USB adapter found" : p);
        box.addActionListener(e -> apply(settings.link(), box.getItemAt(box.getSelectedIndex())));
        field("Serial port", box);
    }

    private static <T> JComboBox<T> combo(T[] values, T selected, Function<T, String> title) {
        final JComboBox<T> box = new JComboBox<>(values);
        box.setSelectedItem(selected);
        box.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            @SuppressWarnings("unchecked")
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean hasFocus) {
                return super.getListCellRendererComponent(list, value == null ? "" : title.apply((T) value),
                        index, isSelected, hasFocus);
            }
        });
        return box;
    }

    private void check(String label, boolean selected, Change<Boolean> change) {
        final JCheckBox box = new JCheckBox(label, selected);
        box.addActionListener(e -> apply(
                change.apply(settings.link().toBuilder(), box.isSelected()).build(), settings.port()));
        wide(box);
    }

    private void heading(String title) {
        final JLabel l = new JLabel(title);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 14f));
        l.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        wide(l);
    }

    private void wide(Component c) {
        final GridBagConstraints g = cell(0);
        g.gridwidth = 2;
        g.weightx = 1;
        form.add(c, g);
        row++;
    }

    private void field(String label, Component c) {
        final JLabel l = new JLabel(label);
        // Some fonts paint slightly wider than they measure, which clipped the longest label.
        l.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
        l.setLabelFor(c);
        form.add(l, cell(0));
        final GridBagConstraints g = cell(1);
        g.weightx = 1;
        form.add(c, g);
        row++;
    }

    private GridBagConstraints cell(int column) {
        final GridBagConstraints g = new GridBagConstraints();
        g.gridx = column;
        g.gridy = row;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.LINE_START;
        g.insets = new Insets(3, 0, 3, column == 0 ? 8 : 0);
        return g;
    }

    /** Wrapping, read-only text that can still be selected and copied. */
    private static JTextArea text(String s) {
        final JTextArea t = new JTextArea(s);
        t.setEditable(false);
        t.setOpaque(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setFont(new JLabel().getFont());
        return t;
    }

    private static Integer[] boxed(int[] values) {
        final Integer[] out = new Integer[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = values[i];
        }
        return out;
    }
}
