package com.workbench.vndlst.service;

import com.workbench.vndlst.model.Vendor;
import com.workbench.vndlst.repository.VendorRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class VendorListingService implements VendorLister {
    /** The total has 11 digits before the decimal point. */
    private static final BigDecimal TOTAL_CAPACITY = new BigDecimal("100000000000");

    private final VendorRepository vendors;

    public VendorListingService(VendorRepository vendors) {
        this.vendors = vendors;
    }

    /** VNDLST-R13: every call reads the table again, starts its total at zero and changes no data. */
    @Override
    public VendorListing list(VendorSelection selection) {
        List<Vendor> listed = new ArrayList<>();
        // VNDLST-R03: the repository passes on the vendors in order of number.
        vendors.forEach(vendor -> {
            if (selection.includes(vendor)) {
                listed.add(vendor);
            }
        });
        // VNDLST-R05: only listed vendors count. VNDLST-R12: without any, the total is zero.
        BigDecimal total = BigDecimal.ZERO;
        for (Vendor vendor : listed) {
            total = addLosingHighDigits(total, vendor.balance());
        }
        return new VendorListing(listed, total);
    }

    /**
     * VNDLST-R06: a negative amount lowers the total.
     *
     * <p>VNDLST-R07: a result above 99,999,999,999.99, or below the same negative amount, LOSES ITS FIRST DIGITS
     * without an error and keeps its sign.
     */
    private static BigDecimal addLosingHighDigits(BigDecimal total, BigDecimal amount) {
        return total.add(amount).remainder(TOTAL_CAPACITY);
    }
}
