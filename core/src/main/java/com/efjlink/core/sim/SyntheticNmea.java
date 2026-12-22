package com.efjlink.core.sim;

import com.efjlink.core.position.NmeaPositionParser;

import java.util.Locale;

/** Writes made-up NMEA 0183 sentences for the simulator and the tests. */
public final class SyntheticNmea {

    private SyntheticNmea() {
    }

    /** An RMC sentence with a valid fix, preceded by a TAG block naming the unit. */
    public static String rmc(String unitId, double lat, double lon, long utcMillis) {
        final long day = Math.floorMod(utcMillis / 1000, 86_400L);
        final String body = String.format(Locale.US, "GPRMC,%02d%02d%02d,A,%s,%s,%s,%s,2.5,90.0,010100,,",
                day / 3600, day / 60 % 60, day % 60,
                angle(lat, 2), lat < 0 ? "S" : "N", angle(lon, 3), lon < 0 ? "W" : "E");
        return tag(unitId) + sentence(body) + "\r\n";
    }

    public static String tag(String unitId) {
        return "\\" + withChecksum("s:" + unitId) + "\\";
    }

    public static String sentence(String body) {
        return "$" + withChecksum(body);
    }

    private static String withChecksum(String covered) {
        return covered + String.format(Locale.US, "*%02X", NmeaPositionParser.checksum(covered));
    }

    private static String angle(double degrees, int degreeDigits) {
        // Work in ten-thousandths of a minute so rounding can never print 60.0000 minutes.
        final long units = Math.round(Math.abs(degrees) * 600_000.0);
        return String.format(Locale.US, "%0" + degreeDigits + "d%02d.%04d",
                units / 600_000, units / 10_000 % 60, units % 10_000);
    }
}
