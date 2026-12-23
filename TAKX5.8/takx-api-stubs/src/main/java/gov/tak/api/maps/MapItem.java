/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.tak.api.maps;

public interface MapItem {
    String getUid();

    String getCotType();

    void setCotType(String cotType);

    default String getTitle() { return null; }

    default String getMetaString(String key, String defaultValue) { return defaultValue; }

    String getRemarks();

    void setRemarks(String remarks);
}
