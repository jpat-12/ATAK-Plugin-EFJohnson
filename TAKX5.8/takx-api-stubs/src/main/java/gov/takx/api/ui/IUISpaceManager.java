/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.takx.api.ui;

import gov.takx.api.toolbar.IToolbarButton;
import gov.takx.platform.ui.ComponentDescriptor;

import java.awt.Component;

public interface IUISpaceManager {
    // The return type is part of the JVM method descriptor: it must be IToolbarButton exactly,
    // or TAKX throws NoSuchMethodError when the app starts.
    IToolbarButton addComponent(ComponentDescriptor componentDescriptor, Component component);

    void removeComponent(Component component);

    void showComponent(Component component);
}
