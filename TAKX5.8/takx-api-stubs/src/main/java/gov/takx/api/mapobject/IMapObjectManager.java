/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.takx.api.mapobject;

import gov.tak.api.maps.PointMapItem;

import java.util.Collection;

public interface IMapObjectManager {
    void deleteMapObject(IMapObject mapObject);

    IMapObject getMapObject(String key);

    IMapObject getSelectedMapObject();

    Collection<? extends IMapObject> getMapObjects();

    boolean setVisible(String key, boolean vis);

    PointMapItem getSelfMarker();
}
