package com.workbench.custlst.print;

import java.time.LocalDate;
import java.util.Objects;

/**
 * What the RPG takes from its job and its printer file, and the repository does not show.
 *
 * @param jobDate the date in the heading, which can differ from today
 * @param pageLength lines on a page
 * @param overflowLine a line printed here or below makes the page full
 */
public record PageSettings(LocalDate jobDate, DateOrder dateOrder, int pageLength, int overflowLine) {
    /** The IBM default. */
    public static final int DEFAULT_PAGE_LENGTH = 66;
    /** The IBM default. */
    public static final int DEFAULT_OVERFLOW_LINE = 60;

    public PageSettings {
        Objects.requireNonNull(jobDate, "jobDate");
        Objects.requireNonNull(dateOrder, "dateOrder");
        if (overflowLine < CustomerListingPrinter.FIRST_CUSTOMER_LINE || overflowLine > pageLength) {
            throw new IllegalArgumentException("The overflow line must be from "
                    + CustomerListingPrinter.FIRST_CUSTOMER_LINE + " to the page length " + pageLength + ", but is "
                    + overflowLine);
        }
    }
}
