package com.workbench.vndlst.cli;

import com.workbench.vndlst.model.Vendor;
import com.workbench.vndlst.repository.memory.InMemoryVendorRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * VENDMAST.csv: comma separated, in UTF-8, with the column names of the DDS in the first line. There is no quoting,
 * so a value cannot contain a comma. The RPG emulator in tools/analyzer reads the same format.
 */
final class VendorFile {
    private static final String HEADER = "VMVEND,VMNAME,VMSTAT,VMBAL";

    private VendorFile() {
    }

    static InMemoryVendorRepository read(Path folder) {
        Path path = folder.resolve("VENDMAST.csv");
        List<String> text = readLines(path);
        if (text.isEmpty() || !text.get(0).equals(HEADER)) {
            throw new IllegalArgumentException(path + ": the first line must be " + HEADER);
        }
        InMemoryVendorRepository vendors = new InMemoryVendorRepository();
        for (int i = 1; i < text.size(); i++) {
            try {
                vendors.add(vendor(text.get(i)));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(path + " line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return vendors;
    }

    private static Vendor vendor(String line) {
        String[] values = line.split(",", -1);
        if (values.length != 4) {
            throw new IllegalArgumentException("expected 4 values but found " + values.length);
        }
        return new Vendor(Integer.parseInt(values[0]), values[1], values[2], new BigDecimal(values[3]));
    }

    private static List<String> readLines(Path path) {
        try {
            return Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
    }
}
