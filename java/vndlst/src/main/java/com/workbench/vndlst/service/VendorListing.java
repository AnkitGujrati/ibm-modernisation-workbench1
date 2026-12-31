package com.workbench.vndlst.service;

import com.workbench.vndlst.model.FieldLimits;
import com.workbench.vndlst.model.Vendor;
import java.math.BigDecimal;
import java.util.List;

/**
 * The listed vendors and what is owed to them together, without layout.
 *
 * @param total 13 digits with 2 decimals; too large a total has lost its first digits, see VendorListingService
 */
public record VendorListing(List<Vendor> vendors, BigDecimal total) {
    public VendorListing {
        vendors = List.copyOf(vendors);
        total = FieldLimits.amount(total, 13, 2, "TOTAL");
    }
}
