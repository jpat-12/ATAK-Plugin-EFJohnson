/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.tak.api.maps;

import gov.tak.api.maps.coords.GeoPoint;
import gov.takx.api.mapobject.IMapObject;

public interface PointMapItem extends IMapObject {
    GeoPoint getPoint();
}
