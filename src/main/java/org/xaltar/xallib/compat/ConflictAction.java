package org.xaltar.xallib.compat;

/** Action triggered when a conflicting mod is installed. */
public enum ConflictAction {
    /** Disable the listed feature keys. */
    DISABLE_FEATURE,
    /** Require the OpenGL backend in AUTO mode. */
    FORCE_OPENGL,
    /** Only emit a warning. */
    WARN
}
