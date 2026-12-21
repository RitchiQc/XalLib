package org.xaltar.xallib.compat;

/** Graphics backend requested by the user. */
public enum GraphicsMode {
    /** Let the resolver choose. */
    AUTO,
    /** Force Vulkan. */
    VULKAN,
    /** Force OpenGL. */
    OPENGL
}
