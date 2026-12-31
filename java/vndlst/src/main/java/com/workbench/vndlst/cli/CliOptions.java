package com.workbench.vndlst.cli;

import com.workbench.vndlst.print.DateOrder;
import com.workbench.vndlst.print.PageSettings;
import com.workbench.vndlst.service.VendorSelection;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;

/** The arguments of the command line. */
record CliOptions(Path folder, VendorSelection selection, PageSettings page) {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("uuuuMMdd").withResolverStyle(ResolverStyle.STRICT);

    /**
     * Reads the arguments.
     *
     * @param today the job date if the arguments have none
     * @throws RuntimeException if the arguments are wrong
     */
    static CliOptions parse(String[] args, LocalDate today) {
        List<String> values = new ArrayList<>();
        LocalDate jobDate = today;
        DateOrder dateOrder = DateOrder.MONTH_DAY_YEAR;
        int pageLength = PageSettings.DEFAULT_PAGE_LENGTH;
        int overflowLine = PageSettings.DEFAULT_OVERFLOW_LINE;
        for (int i = 0; i < args.length; i++) {
            if (!args[i].startsWith("--")) {
                values.add(args[i]);
                continue;
            }
            String option = args[i++];
            if (i == args.length) {
                throw new IllegalArgumentException(option + " needs a value");
            }
            switch (option) {
                case "--date" -> jobDate = LocalDate.parse(args[i], DATE);
                case "--date-order" -> dateOrder = dateOrder(args[i]);
                case "--page-length" -> pageLength = Integer.parseInt(args[i]);
                case "--overflow-line" -> overflowLine = Integer.parseInt(args[i]);
                default -> throw new IllegalArgumentException("Unknown option " + option);
            }
        }
        if (values.isEmpty() || values.size() > 2) {
            throw new IllegalArgumentException("Expected a folder and at most one choice");
        }
        // VNDLST-R14: a missing choice is not replaced by a default.
        VendorSelection selection =
                values.size() == 2 ? VendorSelection.ofCode(values.get(1)) : VendorSelection.NOT_GIVEN;
        return new CliOptions(Path.of(values.get(0)), selection,
                new PageSettings(jobDate, dateOrder, pageLength, overflowLine));
    }

    private static DateOrder dateOrder(String code) {
        return switch (code) {
            case "mdy" -> DateOrder.MONTH_DAY_YEAR;
            case "dmy" -> DateOrder.DAY_MONTH_YEAR;
            case "ymd" -> DateOrder.YEAR_MONTH_DAY;
            default -> throw new IllegalArgumentException("The date order must be mdy, dmy or ymd, not " + code);
        };
    }
}
