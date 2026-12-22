package com.efjlink.takx;

import com.efjlink.core.link.LinkSession;

import com.fazecast.jSerialComm.SerialPort;

import gov.tak.api.comms.commo.ICommonCommoManager;
import gov.tak.api.cot.ICotEventReceiver;
import gov.takx.api.annotation.InvokeOnEDT;
import gov.takx.api.mapobject.IMapObjectManager;
import gov.takx.api.plugin.annotations.AppPlugin;
import gov.takx.api.plugin.annotations.PluginDescriptor;
import gov.takx.api.plugin.annotations.PluginSpecification;
import gov.takx.api.plugin.app.AAppPlugin;
import gov.takx.api.plugin.support.SupportedPlatformVersion;
import gov.takx.api.ui.ComponentPosition;
import gov.takx.platform.ui.ComponentDescriptorBuilder;

import jakarta.inject.Inject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/** TAKX entry point: a docked panel with the link status, start/stop and settings. */
@AppPlugin(
        spec = @PluginSpecification(
                family = EfjLinkConstants.FAMILY,
                type = EfjLinkConstants.TYPE,
                version = EfjLinkConstants.VERSION,
                iconPath = "efjlink.png",
                minimumSupportedVersion = SupportedPlatformVersion.V5_8
        ),
        descriptor = @PluginDescriptor(
                name = EfjLinkConstants.TITLE,
                description = "CoT over P25 packet data through an EF Johnson 5112",
                longDescription = "Sends and receives positions, chat and map items over VHF P25 packet data through "
                        + "an EF Johnson 5112 on a serial cable. Includes a simulated radio. Development build: "
                        + "not yet tested with a real radio.",
                vendor = "TAK-PluginSuite-EFJohnson"
        )
)
public class EfjLinkAppPlugin extends AAppPlugin {

    private static final Logger log = LoggerFactory.getLogger(EfjLinkAppPlugin.class);

    @Inject
    private IMapObjectManager mapObjectManager;

    @Inject
    private ICommonCommoManager commo;

    @Inject
    private ICotEventReceiver cotEventReceiver;

    private TakxHost host;
    private LinkSession session;
    private EfjLinkPanel panel;

    @Override
    public void start() {
        final SettingsFile settings = new SettingsFile(SettingsFile.defaultPath());
        try {
            settings.load();
        } catch (IOException e) {
            log.warn("Using default settings: {}", e.toString());
        }
        host = new TakxHost(mapObjectManager, commo, cotEventReceiver, settings::port);
        session = new LinkSession(host, settings.link(), new SecureRandom());
        host.listenTo(session);
        showPanel(settings);
    }

    @InvokeOnEDT
    private void showPanel(SettingsFile settings) {
        panel = new EfjLinkPanel(session, settings, EfjLinkAppPlugin::portNames);
        host.onChange(panel::refreshLater);
        delegate.getUISpaceManager().addComponent(new ComponentDescriptorBuilder(panel, EfjLinkConstants.TITLE)
                .setIcon(getClass().getClassLoader().getResource("efjlink.png"))
                .setTooltipText("CoT over P25 packet data")
                .setComponentPosition(ComponentPosition.RIGHT)
                .build(), panel);
        delegate.getUISpaceManager().showComponent(panel);
    }

    private static List<String> portNames() {
        final List<String> names = new ArrayList<>();
        for (SerialPort p : SerialPort.getCommPorts()) {
            names.add(p.getSystemPortName());
        }
        return names;
    }

    @Override
    public void stop() {
        if (host != null) {
            host.stopListening();
        }
        if (session != null) {
            session.stop();
        }
        hidePanel();
    }

    @InvokeOnEDT
    private void hidePanel() {
        if (panel != null) {
            panel.dispose();
            delegate.getUISpaceManager().removeComponent(panel);
        }
    }

    @Override
    public void shutdown() {
        panel = null;
        session = null;
        host = null;
    }
}
