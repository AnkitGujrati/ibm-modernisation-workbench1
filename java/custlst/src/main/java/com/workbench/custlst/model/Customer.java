package com.workbench.custlst.model;

import java.math.BigDecimal;

/**
 * A row of CUSTMAST, with only the columns that the listing prints.
 *
 * @param region the sales region, empty if the customer has none
 * @param status A is active, H is on hold, C is closed; other values are not refused
 * @param balance the open balance, negative if we owe the customer
 */
public record Customer(int number, String name, String region, String status, BigDecimal balance) {
    public Customer {
        number = FieldLimits.number(number, 7, "CMCUST");
        name = FieldLimits.text(name, 30, "CMNAME");
        region = CodePage37.require(FieldLimits.text(region, 3, "CMREGN"), "CMREGN");
        status = FieldLimits.text(status, 1, "CMSTAT");
        balance = FieldLimits.amount(balance, 11, 2, "CMBAL");
    }
}
