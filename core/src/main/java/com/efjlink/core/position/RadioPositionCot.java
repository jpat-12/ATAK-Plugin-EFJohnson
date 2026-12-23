package com.efjlink.core.position;

import com.efjlink.core.cot.PliBuilder;

/** Turns a position from a radio's own GPS into the CoT marker ATAK and TAKX draw. */
public final class RadioPositionCot {

    public static final String UID_PREFIX = "efjlink-p25-";
    private static final String NO_ID = "no-id";

    /** Metres of error per unit of HDOP, a usual figure for a consumer GPS receiver. */
    private static final double METRES_PER_HDOP = 5.0;

    private RadioPositionCot() {
    }

    /** Stable for a radio, so each new report moves the same marker. */
    public static String uid(RadioPosition p) {
        return UID_PREFIX + (p.unitId.isEmpty() ? NO_ID : p.unitId);
    }

    /**
     * @param heardAt      when the report arrived, which becomes the event time
     * @param staleSeconds how long before the marker greys out
     */
    public static String build(RadioPosition p, long heardAt, long staleSeconds) {
        return new PliBuilder()
                .uid(uid(p))
                .callsign(p.unitId.isEmpty() ? "P25 radio (no ID)" : "P25 " + p.unitId)
                .point(p.lat, p.lon)
                .hae(p.haeMetres)
                .ce(p.hdop * METRES_PER_HDOP)
                .track(p.courseDegrees, p.speedMps)
                .time(heardAt)
                .staleAfter(staleSeconds)
                .build();
    }
}
