package org.xaltar.xallib.compat;

/** How a mod behaves with the Vulkan renderer. */
public enum ModClass {
    /** Works on Vulkan without changes. */
    VULKAN_READY,
    /** Needs a compatibility patch from the launcher or a companion mod. */
    NEEDS_PATCH,
    /** Requires OpenGL; selecting Vulkan will break it. */
    GL_ONLY
}
