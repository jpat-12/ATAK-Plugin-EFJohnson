/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.takx.platform.ui;

import gov.takx.api.ui.ComponentPosition;

import java.awt.Component;
import java.net.URL;

public class ComponentDescriptorBuilder {
    public ComponentDescriptorBuilder(Component component, String name) { }

    public ComponentDescriptorBuilder setIcon(URL url) { return this; }

    public ComponentDescriptorBuilder setTooltipText(String tooltipText) { return this; }

    public ComponentDescriptorBuilder setComponentPosition(ComponentPosition componentPosition) { return this; }

    public ComponentDescriptor build() { return new ComponentDescriptor(); }
}
