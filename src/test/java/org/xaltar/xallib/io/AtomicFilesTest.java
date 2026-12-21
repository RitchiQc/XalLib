package org.xaltar.xallib.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AtomicFilesTest {
    @Test
    void writesAndReplacesFileWithoutLeavingTemp(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("nested").resolve("data.txt");
        AtomicFiles.writeString(file, "first");
        assertEquals("first", Files.readString(file));
        AtomicFiles.writeString(file, "second");
        assertEquals("second", Files.readString(file));
        assertFalse(Files.exists(dir.resolve("nested").resolve("data.txt.tmp")));
    }
}
