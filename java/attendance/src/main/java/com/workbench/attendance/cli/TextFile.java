package com.workbench.attendance.cli;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** Reads and writes the lines of a file in UTF-8. */
final class TextFile {
    private TextFile() {
    }

    static List<String> read(Path path) {
        try {
            return Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
    }

    /** Replaces the file in one step, so that a failure never leaves half a file. */
    static void write(Path path, List<String> lines) {
        Path next = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            Files.write(next, lines, StandardCharsets.UTF_8);
            Files.move(next, path, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + path, e);
        }
    }
}
