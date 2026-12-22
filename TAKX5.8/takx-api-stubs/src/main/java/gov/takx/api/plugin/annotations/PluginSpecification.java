/*
 * COMPILE-ONLY STUB, hand-written to match the signatures in the TAKX 5.8.0 Plugin API javadoc.
 * Only the members EFJ P25 Link uses are declared. Never packaged: with TAKX installed, the build
 * compiles against TAKX's own jars instead (see ../../README.md).
 */
package gov.takx.api.plugin.annotations;

import gov.takx.api.plugin.support.SupportedPlatformVersion;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface PluginSpecification {
    String family();

    String type();

    String version();

    String iconPath() default "";

    SupportedPlatformVersion minimumSupportedVersion() default SupportedPlatformVersion.V5_0;

    boolean exportControlled() default false;
}
