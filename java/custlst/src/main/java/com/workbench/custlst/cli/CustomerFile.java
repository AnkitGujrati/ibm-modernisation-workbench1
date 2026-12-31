package com.workbench.custlst.cli;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.repository.memory.InMemoryCustomerRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * CUSTMAST.csv: comma separated, in UTF-8, with the column names of the DDS in the first line. There is no quoting,
 * so a value cannot contain a comma. The RPG emulator in tools/analyzer reads the same format.
 *
 * <p>The file has every column of the table, with CMCHGD as yyyy-mm-dd. The values of the columns that the listing does
 * not print are not looked at.
 */
final class CustomerFile {
    private static final List<String> COLUMNS = List.of("CMCUST", "CMNAME", "CMTYPE", "CMSTAT", "CMCRLM", "CMBAL",
            "CMREGN", "CMTERM", "CMSLSP", "CMCHGD");
    private static final String HEADER = String.join(",", COLUMNS);

    private CustomerFile() {
    }

    static InMemoryCustomerRepository read(Path folder) {
        Path path = folder.resolve("CUSTMAST.csv");
        List<String> text = readLines(path);
        if (text.isEmpty() || !text.get(0).equals(HEADER)) {
            throw new IllegalArgumentException(path + ": the first line must be " + HEADER);
        }
        InMemoryCustomerRepository customers = new InMemoryCustomerRepository();
        for (int i = 1; i < text.size(); i++) {
            try {
                customers.add(customer(text.get(i)));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(path + " line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return customers;
    }

    private static Customer customer(String line) {
        String[] values = line.split(",", -1);
        if (values.length != COLUMNS.size()) {
            throw new IllegalArgumentException(
                    "expected " + COLUMNS.size() + " values but found " + values.length);
        }
        return new Customer(Integer.parseInt(value(values, "CMCUST")), value(values, "CMNAME"),
                value(values, "CMREGN"), value(values, "CMSTAT"), new BigDecimal(value(values, "CMBAL")));
    }

    private static String value(String[] values, String column) {
        return values[COLUMNS.indexOf(column)];
    }

    private static List<String> readLines(Path path) {
        try {
            return Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
    }
}
