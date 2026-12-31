package com.workbench.custlst.service;

/**
 * Lists the customers and their open balances by sales region. Replaces RPG program CUSTLST, together with
 * CustomerListingPrinter.
 */
public interface CustomerLister {
    /**
     * Changes nothing in the tables.
     *
     * <p>CUSTLST-R18: if the table cannot be read, the exception goes to the caller and there is no listing.
     */
    CustomerListing list();
}
