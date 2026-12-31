package com.workbench.custlst.print;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The order of day, month and year in the job date. */
public enum DateOrder {
    MONTH_DAY_YEAR("MM/dd/yy"),
    DAY_MONTH_YEAR("dd/MM/yy"),
    YEAR_MONTH_DAY("yy/MM/dd");

    private final DateTimeFormatter format;

    DateOrder(String pattern) {
        format = DateTimeFormatter.ofPattern(pattern, Locale.ROOT);
    }

    /** Eight characters, with a two-digit year. */
    String format(LocalDate date) {
        return format.format(date);
    }
}
