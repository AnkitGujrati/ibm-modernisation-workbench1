package com.workbench.custlst.model;

import static com.workbench.custlst.support.Customers.customer;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import org.junit.Test;

/** The field sizes of qddssrc/CUSTMAST.pf lines 4, 5, 7, 9 and 10: 7P 0, 30A, 1A, 11P 2 and 3A. */
public class CustomerTest {
    private static final String THIRTY = "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234";

    @Test
    public void theLargestValuesFit() {
        Customer customer = new Customer(9999999, THIRTY, "EST", "A", new BigDecimal("999999999.99"));
        assertEquals(THIRTY, customer.name());
        assertEquals("EST", customer.region());
        assertEquals(new BigDecimal("-999999999.99"), customer(-9999999, "EST", "-999999999.99").balance());
    }

    @Test
    public void largerValuesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> customer(10000000, "EST", "0"));
        assertThrows(IllegalArgumentException.class, () -> customer(-10000000, "EST", "0"));
        assertThrows(IllegalArgumentException.class, () -> customer(1, "EAST", "0"));
        assertThrows(IllegalArgumentException.class, () -> customer(1, "EST", "1000000000.00"));
        assertThrows(IllegalArgumentException.class, () -> customer(1, "EST", "0.001"));
        assertThrows(IllegalArgumentException.class,
                () -> new Customer(1, THIRTY + "5", "EST", "A", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new Customer(1, "Acme", "EST", "AA", BigDecimal.ZERO));
    }

    /** A CHAR column comes back filled with blanks up to its length. Blanks in front are part of the value. */
    @Test
    public void trailingBlanksHaveNoMeaning() {
        Customer customer = new Customer(1, " Acme" + " ".repeat(25), " A ", " ", new BigDecimal("5"));
        assertEquals(" Acme", customer.name());
        assertEquals(" A", customer.region());
        assertEquals("", customer.status());
        assertEquals("the decimals of the field", new BigDecimal("5.00"), customer.balance());
        assertEquals("no region", "", customer(1, "   ", "0").region());
    }

    /** A choice of the Java: the euro sign is not in code page 37, so CUSTLST-R02 gives it no place in the order. */
    @Test
    public void aRegionOutsideTheCodePageIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> customer(1, "E\u20ac", "0"));
    }
}
