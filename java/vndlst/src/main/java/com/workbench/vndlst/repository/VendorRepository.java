package com.workbench.vndlst.repository;

import com.workbench.vndlst.model.Vendor;
import java.util.function.Consumer;

/** VENDMAST, the vendors and what is owed to them. This application only reads it. */
public interface VendorRepository {
    /** Passes on every vendor, one at a time, in ascending order of number. */
    void forEach(Consumer<Vendor> action);
}
