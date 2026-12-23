/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.tak.api.maps.coords;

import gov.takx.api.coordinatesystem.ILocation;

public class GeoPoint implements ILocation {
    private final double lat, lon, alt;

    public GeoPoint(double latitude, double longitude) {
        this(latitude, longitude, Double.NaN);
    }

    public GeoPoint(double latitude, double longitude, double altitude) {
        this.lat = latitude;
        this.lon = longitude;
        this.alt = altitude;
    }

    public boolean isValid() { return isValid(lat, lon); }

    public static boolean isValid(double latitude, double longitude) {
        return Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180;
    }

    @Override
    public double getLatitude() { return lat; }

    @Override
    public double getLongitude() { return lon; }

    public double getAltitude() { return alt; }

    public double getCE() { return Double.NaN; }

    public double getLE() { return Double.NaN; }

    @Override
    public double getElevation() { return alt; }

    @Override
    public boolean hasElevation() { return !Double.isNaN(alt); }

    public boolean sameAs(ILocation location) {
        return location != null && location.getLatitude() == lat && location.getLongitude() == lon;
    }
}
