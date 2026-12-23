package com.efjlink.core.position;

/**
 * One position a P25 radio reported from its own GPS receiver.
 *
 * <p>The date in the sentence is deliberately not kept: GPS receivers from the
 * 5100 era can be 1024 weeks out after a GPS week rollover, so callers stamp the
 * position with the time it was heard.
 */
public final class RadioPosition {

    /** Unit id from the sentence's TAG block, or "" when the radio did not say who sent it. */
    public final String unitId;
    public final double lat;
    public final double lon;
    /** Height above the WGS 84 ellipsoid in metres; NaN when not reported. */
    public final double haeMetres;
    /** Metres per second; NaN when not reported. */
    public final double speedMps;
    /** Degrees true; NaN when not reported. */
    public final double courseDegrees;
    /** Horizontal dilution of precision; NaN when not reported. */
    public final double hdop;
    /** UTC time of day of the fix as sent, "hhmmss" with optional decimals; "" when absent. */
    public final String utcTime;

    RadioPosition(String unitId, double lat, double lon, double haeMetres, double speedMps,
                  double courseDegrees, double hdop, String utcTime) {
        this.unitId = unitId;
        this.lat = lat;
        this.lon = lon;
        this.haeMetres = haeMetres;
        this.speedMps = speedMps;
        this.courseDegrees = courseDegrees;
        this.hdop = hdop;
        this.utcTime = utcTime;
    }
}
