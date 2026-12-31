package com.workbench.custlst.service;

import com.workbench.custlst.model.FieldLimits;
import java.math.BigDecimal;
import java.util.List;

/**
 * The listed customers by region and the total of all regions, without layout.
 *
 * @param total 13 digits with 2 decimals; too large a total has lost its first digits, see CustomerListingService
 */
public record CustomerListing(List<RegionGroup> regions, BigDecimal total) {
    public CustomerListing {
        regions = List.copyOf(regions);
        total = FieldLimits.amount(total, 13, 2, "TOTBAL");
    }
}
