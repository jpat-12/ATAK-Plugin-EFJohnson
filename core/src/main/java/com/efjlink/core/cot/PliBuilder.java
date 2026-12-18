package com.efjlink.core.cot;

import java.util.Locale;

/**
 * Builds a compact position report. ATAK's own PLI carries device and version
 * details that cost airtime on a 9600 bps channel; this keeps only what another
 * ATAK needs to draw and name the unit.
 */
public final class PliBuilder {

    private String uid;
    private String callsign;
    private String type = "a-f-G-U-C";
    private double lat;
    private double lon;
    private double hae = 9999999.0;
    private double ce = 9999999.0;
    private double le = 9999999.0;
    private double course = Double.NaN;
    private double speed = Double.NaN;
    private String team;
    private String role;
    private long timeMillis;
    private long staleSeconds = 90;

    public PliBuilder uid(String v) {
        uid = v;
        return this;
    }

    public PliBuilder callsign(String v) {
        callsign = v;
        return this;
    }

    public PliBuilder type(String v) {
        type = v;
        return this;
    }

    public PliBuilder point(double latitude, double longitude) {
        lat = latitude;
        lon = longitude;
        return this;
    }

    /** Height above ellipsoid in metres; NaN means unknown. */
    public PliBuilder hae(double v) {
        hae = Double.isNaN(v) ? 9999999.0 : v;
        return this;
    }

    /** Circular error in metres; NaN means unknown. */
    public PliBuilder ce(double v) {
        ce = Double.isNaN(v) ? 9999999.0 : v;
        return this;
    }

    /** Course in degrees true and speed in metres per second; NaN leaves them out. */
    public PliBuilder track(double courseDeg, double speedMps) {
        course = courseDeg;
        speed = speedMps;
        return this;
    }

    public PliBuilder group(String teamName, String roleName) {
        team = teamName;
        role = roleName;
        return this;
    }

    public PliBuilder time(long millis) {
        timeMillis = millis;
        return this;
    }

    /** Seconds until other units should grey the marker out. */
    public PliBuilder staleAfter(long seconds) {
        staleSeconds = seconds;
        return this;
    }

    public String build() {
        if (uid == null || uid.isEmpty() || callsign == null || callsign.isEmpty()) {
            throw new IllegalStateException("uid and callsign are required");
        }
        final String now = CotTime.format(timeMillis);
        final StringBuilder b = new StringBuilder(320);
        b.append("<event version=\"2.0\" uid=\"").append(esc(uid))
                .append("\" type=\"").append(esc(type))
                .append("\" how=\"m-g\" time=\"").append(now)
                .append("\" start=\"").append(now)
                .append("\" stale=\"").append(CotTime.format(timeMillis + staleSeconds * 1000L))
                .append("\">");
        b.append("<point lat=\"").append(num(lat, 6)).append("\" lon=\"").append(num(lon, 6))
                .append("\" hae=\"").append(num(hae, 1)).append("\" ce=\"").append(num(ce, 1))
                .append("\" le=\"").append(num(le, 1)).append("\"/>");
        b.append("<detail><contact callsign=\"").append(esc(callsign)).append("\"/>");
        if (team != null && !team.isEmpty()) {
            b.append("<__group name=\"").append(esc(team)).append("\" role=\"")
                    .append(esc(role == null ? "Team Member" : role)).append("\"/>");
        }
        if (!Double.isNaN(course) && !Double.isNaN(speed)) {
            b.append("<track course=\"").append(num(course, 1)).append("\" speed=\"")
                    .append(num(speed, 1)).append("\"/>");
        }
        b.append("</detail></event>");
        return b.toString();
    }

    private static String num(double v, int places) {
        return String.format(Locale.US, "%." + places + "f", v);
    }

    static String esc(String s) {
        final StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            final char c = s.charAt(i);
            switch (c) {
                case '&':
                    b.append("&amp;");
                    break;
                case '<':
                    b.append("&lt;");
                    break;
                case '>':
                    b.append("&gt;");
                    break;
                case '"':
                    b.append("&quot;");
                    break;
                case '\'':
                    b.append("&apos;");
                    break;
                default:
                    b.append(c);
            }
        }
        return b.toString();
    }
}
