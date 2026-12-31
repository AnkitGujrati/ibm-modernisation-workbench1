package com.workbench.vndlst.repository.memory;

import com.workbench.vndlst.model.Vendor;
import com.workbench.vndlst.repository.RepositoryException;
import com.workbench.vndlst.repository.VendorRepository;
import java.util.TreeMap;
import java.util.function.Consumer;

public class InMemoryVendorRepository implements VendorRepository {
    private final TreeMap<Integer, Vendor> rows = new TreeMap<>();

    public void add(Vendor vendor) {
        if (rows.putIfAbsent(vendor.number(), vendor) != null) {
            throw new RepositoryException("VENDMAST already has a row with key " + vendor.number());
        }
    }

    /** VNDLST-R03: the map keeps the vendors in numeric order. */
    @Override
    public void forEach(Consumer<Vendor> action) {
        rows.values().forEach(action);
    }
}
