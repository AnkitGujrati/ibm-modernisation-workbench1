package com.workbench.vndlst.support;

import com.workbench.vndlst.model.Vendor;
import com.workbench.vndlst.repository.memory.InMemoryVendorRepository;
import java.math.BigDecimal;
import java.util.List;

/** Vendors for the tests, and the lines that VNDRPT.prtf prints for the sample. */
public final class Vendors {
    /** VNDRPT.prtf lines 2 to 7: columns 2, 60 (edit code Y), 75 and 80, for job date 5 January 2027. */
    public static final String HEADING =
            " Vendor listing                                             1/05/27       Page 0001";
    /** VNDRPT.prtf lines 9 to 12: columns 2, 18, 51 and 60. */
    public static final String TITLES =
            " Vendor number   Vendor name                      Status   Amount owed";

    /**
     * The sample in full, active vendors only. The number ends in column 6 and the amount in column 73, or 74 for
     * its minus sign (VNDRPT.prtf lines 15 to 18). The first vendor is on line 3 + 2 + 1 + 1 = 7. The total is two
     * lines below the last one, in columns 14 to 31: 1,234,567.89 - 30.10 + 0.00 = 1,234,537.79.
     */
    public static final List<String> SAMPLE_PAGE = List.of(
            "",
            "",
            HEADING,
            "",
            TITLES,
            "",
            "     7           Acme Supply                      A          1,234,567.89",
            "   123           Blue Tools                       A                 30.10-",
            " 45678           Zero Balance                     A                   .00",
            "",
            " Total owed       1,234,537.79");

    private Vendors() {
    }

    public static Vendor vendor(int number, String status, String balance) {
        return new Vendor(number, "Vendor", status, new BigDecimal(balance));
    }

    /** Four vendors, not in order of number; number 20 is on hold. */
    public static List<Vendor> sample() {
        return List.of(
                new Vendor(45678, "Zero Balance", "A", new BigDecimal("0.00")),
                new Vendor(20, "Old Paper Co", "H", new BigDecimal("500.00")),
                new Vendor(123, "Blue Tools", "A", new BigDecimal("-30.10")),
                new Vendor(7, "Acme Supply", "A", new BigDecimal("1234567.89")));
    }

    public static InMemoryVendorRepository table(List<Vendor> vendors) {
        InMemoryVendorRepository table = new InMemoryVendorRepository();
        vendors.forEach(table::add);
        return table;
    }
}
