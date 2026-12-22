/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.tak.platform.cot.importer;

import gov.tak.api.cot.ICotEventReceiver;
import gov.tak.api.cot.importer.ImportResult;

import java.util.concurrent.CompletableFuture;

public class CotImportHelper {
    public CotImportHelper(ICotEventReceiver cotEventReceiver) {
        throw new UnsupportedOperationException("stub");
    }

    public CompletableFuture<ImportResult> parseAndImportCot(String cotMessage) {
        throw new UnsupportedOperationException("stub");
    }
}
