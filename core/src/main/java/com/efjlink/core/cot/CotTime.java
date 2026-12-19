package com.efjlink.core.cot;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * CoT timestamps ({@code 2026-12-18T19:30:00.000Z}). Uses SimpleDateFormat, not
 * java.time, because the plugin's minSdk is 21.
 */
public final class CotTime {

    private CotTime() {
    }

    public static String format(long millis) {
        final SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(millis));
    }
}
