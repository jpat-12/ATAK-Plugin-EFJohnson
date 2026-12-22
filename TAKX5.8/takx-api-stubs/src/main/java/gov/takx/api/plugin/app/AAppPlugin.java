/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.takx.api.plugin.app;

public abstract class AAppPlugin {
    protected IAppPluginDelegate delegate;

    protected AAppPlugin() { }

    public void setAppDelegate(IAppPluginDelegate delegate) { this.delegate = delegate; }

    public abstract void start() throws Exception;

    public abstract void stop() throws Exception;

    public abstract void shutdown() throws Exception;

    public String store() { return null; }

    public void restore(String s) { }
}
