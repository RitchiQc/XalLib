package org.xaltar.xallib.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VersionsTest {
    @Test
    void comparesNumericComponents() {
        assertTrue(Versions.compare("0.9.4", "0.8.15") > 0);
        assertTrue(Versions.compare("0.8.15", "0.8.12") > 0);
        assertEquals(0, Versions.compare("0.9", "0.9.0"));
        assertTrue(Versions.compare("26.2", "26.1.2") > 0);
        assertTrue(Versions.compare("26.4.1", "26.4") > 0);
        assertTrue(Versions.compare("1.12.3+26.3-fabric", "1.12") >= 0);
        assertEquals(0, Versions.compare("0.9.4+26.4", "0.9.4"));
        assertTrue(Versions.compare("1.0", null) > 0);
        assertEquals(0, Versions.compare(null, ""));
        assertEquals(0, Versions.compare("", "  "));
        assertEquals(0, Versions.compare("not-a-version", "0.0"));
    }
}
