package com.workbench.vndlst.service;

/** Lists the vendors and what is owed to them. Replaces RPG program VNDLST, together with VendorListingPrinter. */
public interface VendorLister {
    /**
     * Changes nothing in the tables.
     *
     * @throws IllegalStateException if the selection is NOT_GIVEN and there is a vendor
     */
    VendorListing list(VendorSelection selection);
}
