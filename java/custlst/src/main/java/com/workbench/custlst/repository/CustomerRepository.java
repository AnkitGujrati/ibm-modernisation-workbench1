package com.workbench.custlst.repository;

import com.workbench.custlst.model.Customer;
import java.util.function.Consumer;

/** CUSTMAST, the customers and their open balances. This application only reads it. */
public interface CustomerRepository {
    /** Passes on every customer, one at a time, in the order of {@link CustomerOrder#BY_REGION}. */
    void forEach(Consumer<Customer> action);
}
