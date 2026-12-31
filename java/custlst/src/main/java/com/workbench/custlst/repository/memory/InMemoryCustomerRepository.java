package com.workbench.custlst.repository.memory;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.repository.CustomerOrder;
import com.workbench.custlst.repository.CustomerRepository;
import com.workbench.custlst.repository.RepositoryException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public class InMemoryCustomerRepository implements CustomerRepository {
    private final Map<Integer, Customer> rows = new HashMap<>();

    public void add(Customer customer) {
        if (rows.putIfAbsent(customer.number(), customer) != null) {
            throw new RepositoryException("CUSTMAST already has a row with key " + customer.number());
        }
    }

    /** CUSTLST-R02: sorted at every call. */
    @Override
    public void forEach(Consumer<Customer> action) {
        rows.values().stream().sorted(CustomerOrder.BY_REGION).forEachOrdered(action);
    }
}
