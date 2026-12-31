package com.workbench.vndlst.model;

import static com.workbench.vndlst.support.Vendors.vendor;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import org.junit.Test;

/** The field sizes of qddssrc/VENDMAST.pf lines 4 to 7: 5P 0, 30A, 1A and 11P 2. */
public class VendorTest {
    private static final String THIRTY = "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234";

    @Test
    public void theLargestValuesFit() {
        Vendor vendor = new Vendor(99999, THIRTY, "A", new BigDecimal("999999999.99"));
        assertEquals(THIRTY, vendor.name());
        assertEquals(new BigDecimal("-999999999.99"), vendor(-99999, "A", "-999999999.99").balance());
    }

    @Test
    public void largerValuesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> vendor(100000, "A", "0"));
        assertThrows(IllegalArgumentException.class, () -> vendor(-100000, "A", "0"));
        assertThrows(IllegalArgumentException.class, () -> vendor(1, "AA", "0"));
        assertThrows(IllegalArgumentException.class, () -> vendor(1, "A", "1000000000.00"));
        assertThrows(IllegalArgumentException.class, () -> vendor(1, "A", "0.001"));
        assertThrows(IllegalArgumentException.class, () -> new Vendor(1, THIRTY + "5", "A", BigDecimal.ZERO));
    }

    /** A CHAR column comes back filled with blanks up to its length. Blanks in front are part of the name. */
    @Test
    public void trailingBlanksHaveNoMeaning() {
        Vendor vendor = new Vendor(1, " Acme" + " ".repeat(25), " ", new BigDecimal("5"));
        assertEquals(" Acme", vendor.name());
        assertEquals("", vendor.status());
        assertEquals("the decimals of the field", new BigDecimal("5.00"), vendor.balance());
    }

    /** VNDLST L11: only a capital A. */
    @Test
    public void onlyACapitalAIsActive() {
        assertTrue(vendor(1, "A", "0").isActive());
        for (String status : new String[] {"H", "a", " ", "", "Y", "1"}) {
            assertFalse(status, vendor(1, status, "0").isActive());
        }
    }
}
