package com.workbench.attendance.cli;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** One table as a comma separated file in UTF-8: a header line with the column names, no quoting. */
class CsvFile {
    private final Path path;
    private final String header;

    CsvFile(Path path, String header) {
        this.path = path;
        this.header = header;
    }

    <R> List<R> read(Function<String[], R> toRecord) {
        List<String> text;
        try {
            text = Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
        if (text.isEmpty() || !text.get(0).equals(header)) {
            throw new IllegalArgumentException(path + ": the first line must be " + header);
        }
        int columns = header.split(",").length;
        List<R> records = new ArrayList<>();
        for (int i = 1; i < text.size(); i++) {
            String[] values = text.get(i).split(",", -1);
            if (values.length != columns) {
                throw new IllegalArgumentException(
                        path + " line " + (i + 1) + ": expected " + columns + " values but found " + values.length);
            }
            try {
                records.add(toRecord.apply(values));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(path + " line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return records;
    }

    /** Replaces the file in one step, so that a failure never leaves half a table. */
    <R> void write(List<R> records, Function<R, List<Object>> toValues) {
        List<String> text = new ArrayList<>();
        text.add(header);
        for (R record : records) {
            text.add(line(toValues.apply(record)));
        }
        Path next = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            Files.writeString(next, String.join("\n", text) + "\n", StandardCharsets.UTF_8);
            Files.move(next, path, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + path, e);
        }
    }

    private static String line(List<Object> values) {
        // No value contains a comma: texts were read from such a file, or ScriptedScreens has checked them.
        return String.join(",", values.stream().map(String::valueOf).toList());
    }
}
