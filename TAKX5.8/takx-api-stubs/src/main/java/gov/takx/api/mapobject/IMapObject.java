/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.takx.api.mapobject;

import gov.tak.api.maps.MapItem;
import gov.tak.api.maps.coords.GeoPoint;
import gov.takx.api.coordinatesystem.ILocation;

import java.awt.image.BufferedImage;

public interface IMapObject extends MapItem {
    void setVisible(boolean visible);

    boolean isVisible();

    default boolean setLocation(ILocation location, boolean manualLocation) { return false; }

    GeoPoint getLocation();

    default boolean hasLocation() { return true; }

    void setDescription(String description);

    void setName(String name);

    String getName();

    String getKey();

    void setExternalIconImage(BufferedImage image);

    default void resetIconImage() { }
}
