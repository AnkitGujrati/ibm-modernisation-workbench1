package com.workbench.custlst.repository;

import com.workbench.custlst.model.CodePage37;
import com.workbench.custlst.model.Customer;
import java.util.Comparator;

/** The order of logical file CUSTML1. */
public final class CustomerOrder {
    /**
     * CUSTLST-R02: by region in the text order of code page 37, so customers without a region come first, and by number
     * within a region.
     */
    public static final Comparator<Customer> BY_REGION =
            Comparator.comparing(Customer::region, CodePage37::compare).thenComparingInt(Customer::number);

    private CustomerOrder() {
    }
}
