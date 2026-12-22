/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.takx.api.coordinatesystem;

public interface ILocation {
    double getLatitude();

    double getLongitude();

    double getElevation();

    boolean hasElevation();
}
