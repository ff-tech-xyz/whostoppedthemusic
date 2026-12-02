package xyz.pyrehaven.whostoppedthemusic.compat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method that only matters on some Minecraft versions, on purpose.
 * Example: an override of a game method that was renamed, where the class also has a
 * twin method under the other name. tools/LinkCheck.java doesn't report these as lost.
 */
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface VersionGated {
    /** Which versions the method is for, e.g. "26.3+" or "26.1-26.2". */
    String value();
}
