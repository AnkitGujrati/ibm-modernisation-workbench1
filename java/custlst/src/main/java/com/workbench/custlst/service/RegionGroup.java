package com.workbench.custlst.service;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.model.FieldLimits;
import java.math.BigDecimal;
import java.util.List;

/**
 * The customers of one sales region and their open balances together.
 *
 * @param region empty for the group of customers without a region
 * @param total 13 digits with 2 decimals; too large a total has lost its first digits, see CustomerListingService
 */
public record RegionGroup(String region, List<Customer> customers, BigDecimal total) {
    public RegionGroup {
        customers = List.copyOf(customers);
        total = FieldLimits.amount(total, 13, 2, "RGNBAL");
    }

    public boolean isWithoutRegion() {
        return region.isEmpty();
    }
}
