package com.workbench.attendance.cli;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * One table as a comma separated file in UTF-8, with the column names in the first line. A value with a comma or a
 * double quote, such as a reason that a user typed, stands in double quotes. A value never contains a line end.
 */
class CsvFile {
    private final Path path;
    private final String header;

    CsvFile(Path path, String header) {
        this.path = path;
        this.header = header;
    }

    <R> List<R> read(Function<List<String>, R> toRecord) {
        List<String> text = TextFile.read(path);
        if (text.isEmpty() || !text.get(0).equals(header)) {
            throw new IllegalArgumentException(path + ": the first line must be " + header);
        }
        int columns = header.split(",").length;
        List<R> records = new ArrayList<>();
        for (int i = 1; i < text.size(); i++) {
            try {
                List<String> values = split(text.get(i));
                if (values.size() != columns) {
                    throw new IllegalArgumentException("expected " + columns + " values but found " + values.size());
                }
                records.add(toRecord.apply(values));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(path + " line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return records;
    }

    <R> void write(List<R> records, Function<R, List<Object>> toValues) {
        List<String> text = new ArrayList<>();
        text.add(header);
        for (R record : records) {
            text.add(toValues.apply(record).stream().map(CsvFile::quoted).collect(Collectors.joining(",")));
        }
        TextFile.write(path, text);
    }

    private static String quoted(Object value) {
        String text = String.valueOf(value);
        return text.contains(",") || text.contains("\"") ? '"' + text.replace("\"", "\"\"") + '"' : text;
    }

    private static List<String> split(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes && c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                value.append(c);
                i++;
            } else if (c == '"' && (inQuotes || value.length() == 0)) {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                values.add(value.toString());
                value.setLength(0);
            } else {
                value.append(c);
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException("a double quote is not closed");
        }
        values.add(value.toString());
        return values;
    }
}
