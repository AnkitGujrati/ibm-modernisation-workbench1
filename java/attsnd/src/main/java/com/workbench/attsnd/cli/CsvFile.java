package com.workbench.attsnd.cli;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One table as a comma separated file in UTF-8, with the column names in the first line. There is no quoting, so a
 * value cannot contain a comma. The RPG emulator in tools/analyzer uses the same format.
 */
class CsvFile {
    private final Path path;
    private final String header;
    private final int columns;

    CsvFile(Path path, String header) {
        this.path = path;
        this.header = header;
        columns = header.split(",").length;
    }

    /** Passes on the values of each row. An error names the line. */
    void read(Consumer<List<String>> row) {
        List<String> text = TextFile.read(path);
        if (text.isEmpty() || !text.get(0).equals(header)) {
            throw new IllegalArgumentException(path + ": the first line must be " + header);
        }
        for (int i = 1; i < text.size(); i++) {
            try {
                List<String> values = List.of(text.get(i).split(",", -1));
                if (values.size() != columns) {
                    throw new IllegalArgumentException("expected " + columns + " values but found " + values.size());
                }
                row.accept(values);
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(path + " line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
    }

    <R> void write(List<R> records, Function<R, List<Object>> toValues) {
        List<String> text = new ArrayList<>();
        text.add(header);
        for (R record : records) {
            text.add(String.join(",", toValues.apply(record).stream().map(String::valueOf).toList()));
        }
        TextFile.write(path, text);
    }
}
