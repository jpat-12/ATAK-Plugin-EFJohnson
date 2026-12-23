package com.atakmap.android.efjlink.plugin;

import android.content.SharedPreferences;

import com.efjlink.core.config.LinkSettings;
import com.efjlink.core.framing.FramingMode;

/** Stores {@link LinkSettings} in ATAK's shared preferences. Every key is prefixed "efjlink.". */
final class SettingsPrefs {

    private static final String TRANSPORT = "efjlink.transport";
    private static final String FRAMING = "efjlink.framing";
    private static final String BAUD = "efjlink.baud";
    private static final String PLI = "efjlink.pliSeconds";
    private static final String COMPRESS = "efjlink.compress";
    private static final String CHAT = "efjlink.sendChat";
    private static final String MAP = "efjlink.sendMap";
    private static final String PEERS = "efjlink.simPeers";
    private static final String RADIO_GPS = "efjlink.simRadioGps";

    private final SharedPreferences prefs;

    SettingsPrefs(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    LinkSettings load() {
        final LinkSettings d = LinkSettings.defaults();
        return LinkSettings.builder()
                .transport(LinkSettings.TransportKind.fromName(prefs.getString(TRANSPORT, d.transport.name())))
                .framing(FramingMode.fromName(prefs.getString(FRAMING, d.framing.name())))
                .baudRate(prefs.getInt(BAUD, d.baudRate))
                .pliIntervalSeconds(prefs.getInt(PLI, d.pliIntervalSeconds))
                .compress(prefs.getBoolean(COMPRESS, d.compress))
                .sendChat(prefs.getBoolean(CHAT, d.sendChat))
                .sendMapData(prefs.getBoolean(MAP, d.sendMapData))
                .simulatedPeers(prefs.getInt(PEERS, d.simulatedPeers))
                .simulatedRadioGps(prefs.getBoolean(RADIO_GPS, d.simulatedRadioGps))
                .build();
    }

    void save(LinkSettings s) {
        prefs.edit()
                .putString(TRANSPORT, s.transport.name())
                .putString(FRAMING, s.framing.name())
                .putInt(BAUD, s.baudRate)
                .putInt(PLI, s.pliIntervalSeconds)
                .putBoolean(COMPRESS, s.compress)
                .putBoolean(CHAT, s.sendChat)
                .putBoolean(MAP, s.sendMapData)
                .putInt(PEERS, s.simulatedPeers)
                .putBoolean(RADIO_GPS, s.simulatedRadioGps)
                .apply();
    }
}
