package com.atakmap.android.efjlink.plugin;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import com.atak.plugins.impl.PluginContextProvider;
import com.atak.plugins.impl.PluginLayoutInflater;
import com.atakmap.android.maps.MapView;
import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.framing.FramingMode;
import com.efjlink.core.link.LinkStats;
import com.efjlink.core.radio.RadioTransport;

import gov.tak.api.plugin.IPlugin;
import gov.tak.api.plugin.IServiceController;
import gov.tak.api.ui.IHostUIService;
import gov.tak.api.ui.Pane;
import gov.tak.api.ui.PaneBuilder;
import gov.tak.api.ui.ToolbarItem;
import gov.tak.api.ui.ToolbarItemAdapter;
import gov.tak.platform.marshal.MarshalManager;

import java.util.Locale;

/**
 * EFJ P25 Link entry point (registered in assets/plugin.xml): a toolbar button
 * that opens a pane with the link status, start/stop, and settings.
 */
public class EfjLinkPlugin implements IPlugin, LinkController.StateListener {

    private static final int[] PLI_CHOICES = {10, 15, 30, 60, 120};
    private static final int[] PEER_CHOICES = {0, 1, 3, 5};
    private static final long REFRESH_MILLIS = 1000;

    private final Context pluginContext;
    private final IHostUIService uiService;
    private final ToolbarItem toolbarItem;
    private final Handler main = new Handler(Looper.getMainLooper());
    private LinkController controller;
    private Pane pane;
    private View paneView;

    private final Runnable refresher = new Runnable() {
        @Override
        public void run() {
            if (pane != null && uiService != null && uiService.isPaneVisible(pane)) {
                renderStatus();
                main.postDelayed(this, REFRESH_MILLIS);
            }
        }
    };

    public EfjLinkPlugin(IServiceController serviceController) {
        final PluginContextProvider ctxProvider = serviceController.getService(PluginContextProvider.class);
        pluginContext = ctxProvider.getPluginContext();
        pluginContext.setTheme(R.style.ATAKPluginTheme);
        uiService = serviceController.getService(IHostUIService.class);

        // The identifier must stay fixed, or ATAK loses the button's place
        // after the user moves it on the toolbar.
        toolbarItem = new ToolbarItem.Builder(
                pluginContext.getString(R.string.app_name),
                MarshalManager.marshal(
                        pluginContext.getResources().getDrawable(R.drawable.ic_launcher),
                        android.graphics.drawable.Drawable.class,
                        gov.tak.api.commons.graphics.Bitmap.class))
                .setListener(new ToolbarItemAdapter() {
                    @Override
                    public void onClick(ToolbarItem item) {
                        showPane();
                    }
                })
                .setIdentifier(pluginContext.getPackageName())
                .build();
    }

    @Override
    public void onStart() {
        final Context atak = MapView.getMapView().getContext();
        controller = new LinkController(atak, PreferenceManager.getDefaultSharedPreferences(atak), this);
        if (uiService != null) {
            uiService.addToolbarItem(toolbarItem);
        }
    }

    @Override
    public void onStop() {
        main.removeCallbacks(refresher);
        if (controller != null) {
            controller.stop();
        }
        if (uiService == null) {
            return;
        }
        if (pane != null && uiService.isPaneVisible(pane)) {
            uiService.closePane(pane);
        }
        uiService.removeToolbarItem(toolbarItem);
    }

    @Override
    public void onLinkStateChanged() {
        main.post(() -> {
            if (paneView != null) {
                renderStatus();
            }
        });
    }

    private void showPane() {
        if (uiService == null) {
            return;
        }
        if (pane == null) {
            paneView = PluginLayoutInflater.inflate(pluginContext, R.layout.efj_pane, null);
            pane = new PaneBuilder(paneView)
                    .setMetaValue(Pane.RELATIVE_LOCATION, Pane.Location.Default)
                    .setMetaValue(Pane.PREFERRED_WIDTH_RATIO, 0.4D)
                    .setMetaValue(Pane.PREFERRED_HEIGHT_RATIO, 0.5D)
                    .build();
            paneView.findViewById(R.id.start_stop).setOnClickListener(v -> {
                if (controller.isRunning()) {
                    controller.stop();
                } else {
                    controller.start();
                }
                renderStatus();
            });
        }
        renderSettings();
        renderStatus();
        if (!uiService.isPaneVisible(pane)) {
            uiService.showPane(pane, null);
        }
        main.removeCallbacks(refresher);
        main.postDelayed(refresher, REFRESH_MILLIS);
    }

    private void renderStatus() {
        final TextView banner = paneView.findViewById(R.id.state_banner);
        final RadioTransport.State state = controller.transportState();
        final int colour;
        if (!controller.isRunning()) {
            colour = R.color.state_down;
        } else if (state == RadioTransport.State.CONNECTED) {
            colour = R.color.state_ok;
        } else if (state == RadioTransport.State.ERROR) {
            colour = R.color.state_down;
        } else {
            colour = R.color.state_wait;
        }
        banner.setBackgroundColor(pluginContext.getResources().getColor(colour));
        banner.setText(controller.isRunning() ? controller.transportDetail() : "Link stopped");

        final StringBuilder b = new StringBuilder();
        final LinkStats s = controller.stats();
        if (s != null) {
            final long now = System.currentTimeMillis();
            b.append(String.format(Locale.US, "Sent %d messages (%s, %.1f s on air)\n",
                    s.framesSent, bytes(s.bytesSent), s.airtimeMillis / 1000.0));
            b.append(String.format(Locale.US, "Received %d messages (%s)\n", s.framesReceived, bytes(s.bytesReceived)));
            if (s.radioPositions > 0 || s.radioNoFix > 0) {
                b.append(String.format(Locale.US, "Radio GPS positions %d, no satellite fix %d\n",
                        s.radioPositions, s.radioNoFix));
            }
            b.append("Waiting to send: ").append(s.queueDepth).append('\n');
            b.append("Last heard: ").append(ago(s.lastReceivedAt, now)).append('\n');
            if (s.receiveErrors > 0 || s.dropped > 0) {
                b.append(String.format(Locale.US, "Bad frames %d, dropped %d, duplicates %d\n",
                        s.receiveErrors, s.dropped, s.duplicates));
            }
            if (s.lastError != null) {
                b.append("Last problem: ").append(s.lastError).append('\n');
            }
        }
        final String peers = controller.peersSummary();
        if (peers != null) {
            b.append("Simulator: ").append(peers).append('\n');
        }
        ((TextView) paneView.findViewById(R.id.stats_text)).setText(b.toString().trim());
        ((Button) paneView.findViewById(R.id.start_stop)).setText(
                controller.isRunning() ? R.string.stop : R.string.start);
    }

    private void renderSettings() {
        final LinkSettings s = controller.settings();

        final RadioGroup transport = paneView.findViewById(R.id.transport_group);
        fill(transport, LinkSettings.TransportKind.values().length, i -> LinkSettings.TransportKind.values()[i].title(),
                s.transport.ordinal(),
                i -> controller.settings().toBuilder().transport(LinkSettings.TransportKind.values()[i]).build());

        final RadioGroup framing = paneView.findViewById(R.id.framing_group);
        fill(framing, FramingMode.values().length, i -> FramingMode.values()[i].title(), s.framing.ordinal(),
                i -> controller.settings().toBuilder().framing(FramingMode.values()[i]).build());

        final RadioGroup baud = paneView.findViewById(R.id.baud_group);
        fill(baud, LinkSettings.BAUD_RATES.length, i -> String.valueOf(LinkSettings.BAUD_RATES[i]),
                indexOf(LinkSettings.BAUD_RATES, s.baudRate),
                i -> controller.settings().toBuilder().baudRate(LinkSettings.BAUD_RATES[i]).build());

        final RadioGroup pli = paneView.findViewById(R.id.pli_group);
        fill(pli, PLI_CHOICES.length, i -> PLI_CHOICES[i] + " s", indexOf(PLI_CHOICES, s.pliIntervalSeconds),
                i -> controller.settings().toBuilder().pliIntervalSeconds(PLI_CHOICES[i]).build());

        final RadioGroup peers = paneView.findViewById(R.id.peers_group);
        fill(peers, PEER_CHOICES.length, i -> PEER_CHOICES[i] + (PEER_CHOICES[i] == 1 ? " unit" : " units"),
                indexOf(PEER_CHOICES, s.simulatedPeers),
                i -> controller.settings().toBuilder().simulatedPeers(PEER_CHOICES[i]).build());

        check(R.id.compress, s.compress, v -> controller.settings().toBuilder().compress(v).build());
        check(R.id.send_chat, s.sendChat, v -> controller.settings().toBuilder().sendChat(v).build());
        check(R.id.sim_radio_gps, s.simulatedRadioGps,
                v -> controller.settings().toBuilder().simulatedRadioGps(v).build());
        check(R.id.send_map, s.sendMapData, v -> controller.settings().toBuilder().sendMapData(v).build());
    }

    private interface Label {
        String of(int index);
    }

    private interface Choice {
        LinkSettings apply(int index);
    }

    private interface Toggle {
        LinkSettings apply(boolean value);
    }

    private void fill(RadioGroup group, int count, Label label, int selected, Choice choice) {
        group.setOnCheckedChangeListener(null);
        group.removeAllViews();
        for (int i = 0; i < count; i++) {
            final RadioButton rb = new RadioButton(pluginContext);
            rb.setId(View.generateViewId());
            rb.setTag(i);
            rb.setText(label.of(i));
            rb.setTextColor(Color.WHITE);
            group.addView(rb);
            if (i == selected) {
                group.check(rb.getId());
            }
        }
        group.setOnCheckedChangeListener((g, checkedId) -> {
            final View v = g.findViewById(checkedId);
            if (v != null && v.getTag() instanceof Integer) {
                controller.updateSettings(choice.apply((Integer) v.getTag()));
                renderStatus();
            }
        });
    }

    private void check(int id, boolean value, Toggle toggle) {
        final CheckBox cb = paneView.findViewById(id);
        cb.setOnCheckedChangeListener(null);
        cb.setChecked(value);
        cb.setOnCheckedChangeListener((b, checked) -> {
            controller.updateSettings(toggle.apply(checked));
            renderStatus();
        });
    }

    private static int indexOf(int[] values, int v) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == v) {
                return i;
            }
        }
        return -1;
    }

    private static String bytes(long n) {
        return n < 10_000 ? n + " B" : String.format(Locale.US, "%.1f kB", n / 1000.0);
    }

    private static String ago(long at, long now) {
        if (at == 0) {
            return "nothing yet";
        }
        return DateUtils.getRelativeTimeSpanString(at, now, DateUtils.SECOND_IN_MILLIS).toString();
    }
}
