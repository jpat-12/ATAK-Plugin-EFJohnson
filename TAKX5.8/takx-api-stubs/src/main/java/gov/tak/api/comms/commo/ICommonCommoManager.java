/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.tak.api.comms.commo;

/** An injectable service in TAKX 5.8. */
public interface ICommonCommoManager {
    void addCotSendListener(ICotSendListener listener);

    void removeCotSendListener(ICotSendListener listener);
}
