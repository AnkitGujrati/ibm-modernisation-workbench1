package com.workbench.custlst.service;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.repository.CustomerRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CustomerListingService implements CustomerLister {
    /** A total has 11 digits before the decimal point. */
    private static final BigDecimal TOTAL_CAPACITY = new BigDecimal("100000000000");

    private final CustomerRepository customers;

    public CustomerListingService(CustomerRepository customers) {
        this.customers = customers;
    }

    /** CUSTLST-R17: every call reads the table again, starts its totals at zero and changes no data. */
    @Override
    public CustomerListing list() {
        List<RegionGroup> regions = new ArrayList<>();
        // CUSTLST-R07: the final total is the sum of the region totals. CUSTLST-R16: without any customer it is zero.
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<String, List<Customer>> region : customersByRegion().entrySet()) {
            RegionGroup group = new RegionGroup(region.getKey(), region.getValue(), regionTotal(region.getValue()));
            regions.add(group);
            total = addLosingHighDigits(total, group.total());
        }
        return new CustomerListing(regions, total);
    }

    /**
     * CUSTLST-R01: every customer is included, whatever the status or balance.
     *
     * <p>CUSTLST-R02: the repository passes on the customers in order of region and number, and the map keeps it.
     *
     * <p>CUSTLST-R08, changed: customers without a region are a group like any other. The RPG counted their balances in
     * the next region. CUSTLST-R09, changed: so their balances also count when no customer has a region.
     */
    private Map<String, List<Customer>> customersByRegion() {
        Map<String, List<Customer>> byRegion = new LinkedHashMap<>();
        customers.forEach(customer ->
                byRegion.computeIfAbsent(customer.region(), region -> new ArrayList<>()).add(customer));
        return byRegion;
    }

    /** CUSTLST-R04: the open balances of the customers of one region, starting at zero. */
    private static BigDecimal regionTotal(List<Customer> customers) {
        BigDecimal total = BigDecimal.ZERO;
        for (Customer customer : customers) {
            total = addLosingHighDigits(total, customer.balance());
        }
        return total;
    }

    /**
     * CUSTLST-R11: a negative amount lowers the total.
     *
     * <p>CUSTLST-R12: a result above 99,999,999,999.99, or below the same negative amount, LOSES ITS FIRST DIGITS
     * without an error and keeps its sign. This happens at every addition, so a region total that lost digits also
     * goes into the final total in that form.
     */
    private static BigDecimal addLosingHighDigits(BigDecimal total, BigDecimal amount) {
        return total.add(amount).remainder(TOTAL_CAPACITY);
    }
}
