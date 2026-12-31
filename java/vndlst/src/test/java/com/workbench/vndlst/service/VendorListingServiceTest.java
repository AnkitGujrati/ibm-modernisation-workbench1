package com.workbench.vndlst.service;

import static com.workbench.vndlst.support.Vendors.table;
import static com.workbench.vndlst.support.Vendors.vendor;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.vndlst.model.Vendor;
import com.workbench.vndlst.repository.RepositoryException;
import com.workbench.vndlst.repository.memory.InMemoryVendorRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Expected values are worked out from VNDLST.rpgle (L = line) and the field sizes in qddssrc. */
public class VendorListingServiceTest {
    /** Every kind of status. The amounts have different digits, so each total shows who is in it. */
    private static final List<Vendor> EVERY_STATUS = List.of(vendor(1, "A", "1.00"), vendor(2, "H", "20.00"),
            vendor(3, "", "300.00"), vendor(4, "a", "4000.00"), vendor(5, "X", "50000.00"), vendor(6, "A", "6.00"));

    private static VendorListing list(String choice, List<Vendor> vendors) {
        return new VendorListingService(table(vendors)).list(VendorSelection.ofCode(choice));
    }

    private static List<Integer> numbers(VendorListing listing) {
        return listing.vendors().stream().map(Vendor::number).toList();
    }

    private static void assertTotal(String expected, VendorListing listing) {
        assertEquals(new BigDecimal(expected), listing.total());
    }

    /** L11: only status A. Total 1 + 6 = 7: the other four are not in it (L18 is inside the IF). */
    @Test
    public void choiceNListsOnlyActiveVendors() {
        VendorListing listing = list("N", EVERY_STATUS);
        assertEquals(List.of(1, 6), numbers(listing));
        assertTotal("7.00", listing);
    }

    /** L12: every status. Total 1 + 20 + 300 + 4000 + 50000 + 6 = 54327. */
    @Test
    public void choiceYListsEveryStatus() {
        VendorListing listing = list("Y", EVERY_STATUS);
        assertEquals(EVERY_STATUS, listing.vendors());
        assertTotal("54327.00", listing);
    }

    /** L12 compares with a capital Y only; no other value is checked or refused. */
    @Test
    public void anyOtherChoiceMeansActiveOnly() {
        for (String choice : new String[] {"y", " ", "", "A", "H", "1", "n"}) {
            VendorListing listing = list(choice, EVERY_STATUS);
            assertEquals("choice '" + choice + "'", List.of(1, 6), numbers(listing));
            assertTotal("7.00", listing);
        }
    }

    /** L8 to L9 and L20: by VMVEND, packed 5.0, so by number and not as text. */
    @Test
    public void vendorsComeInNumericOrder() {
        List<Vendor> shuffled = List.of(vendor(45678, "A", "0"), vendor(100, "A", "0"), vendor(9, "A", "0"),
                vendor(99999, "A", "0"), vendor(-5, "A", "0"), vendor(0, "A", "0"), vendor(20, "A", "0"));
        assertEquals(List.of(-5, 0, 9, 20, 100, 45678, 99999), numbers(list("N", shuffled)));
    }

    /** VENDMAST.pf line 2: UNIQUE. */
    @Test
    public void aVendorNumberExistsOnce() {
        InMemoryVendorRepository table = table(List.of(vendor(7, "A", "1")));
        assertThrows(RepositoryException.class, () -> table.add(vendor(7, "H", "2")));
    }

    /** L18: 100.25 - 30.10 = 70.15; a zero balance is listed and changes nothing. */
    @Test
    public void aNegativeAmountLowersTheTotal() {
        VendorListing listing =
                list("N", List.of(vendor(1, "A", "100.25"), vendor(2, "A", "-30.10"), vendor(3, "A", "0.00")));
        assertEquals(List.of(1, 2, 3), numbers(listing));
        assertTotal("70.15", listing);
    }

    /** 100.00 - 250.00 = -150.00. */
    @Test
    public void theTotalCanBeNegative() {
        assertTotal("-150.00", list("N", List.of(vendor(1, "A", "100.00"), vendor(2, "A", "-250.00"))));
    }

    /** L4 and L18: TOTAL and VMBAL both have two decimals, so cents add up exactly: 3 x 0.01 + 0.99 = 1.02. */
    @Test
    public void centsAreNotRounded() {
        assertTotal("1.02", list("N", List.of(vendor(1, "A", "0.01"), vendor(2, "A", "0.01"), vendor(3, "A", "0.01"),
                vendor(4, "A", "0.99"))));
    }

    /** One hundred vendors of 999,999,999.99, together 99,999,999,999.00, and then the given amounts. */
    private static List<Vendor> hundredLargest(String sign, String... more) {
        List<Vendor> vendors = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            vendors.add(vendor(i, "A", sign + "999999999.99"));
        }
        for (String amount : more) {
            vendors.add(vendor(vendors.size() + 1, "A", amount));
        }
        return vendors;
    }

    /** L4: 13 digits. 99,999,999,999.00 + 0.99 is the largest total that fits. */
    @Test
    public void theLargestTotalFits() {
        assertTotal("99999999999.00", list("N", hundredLargest("")));
        assertTotal("99999999999.99", list("N", hundredLargest("", "0.99")));
        assertTotal("-99999999999.99", list("N", hundredLargest("-", "-0.99")));
    }

    /**
     * L18, fixed-format ADD into 13 digits: 101 x 999,999,999.99 = 100,999,999,998.99 loses its first digit and gives
     * 999,999,998.99; the negative total loses the same digit and keeps its sign.
     */
    @Test
    public void aTotalThatIsTooLargeLosesItsFirstDigits() {
        assertTotal("999999998.99", list("N", hundredLargest("", "999999999.99")));
        assertTotal("-999999998.99", list("N", hundredLargest("-", "-999999999.99")));
    }

    /**
     * L18: the digit is lost at the ADD, not at the end. 99,999,999,999.00 + 1.00 = 100,000,000,000.00 becomes 0.00,
     * and then 0.00 - 5.00 = -5.00. Cutting only the final sum of 99,999,999,995.00 would change nothing.
     */
    @Test
    public void theDigitsAreLostAtEachAddition() {
        assertTotal("0.00", list("N", hundredLargest("", "1.00")));
        assertTotal("-5.00", list("N", hundredLargest("", "1.00", "-5.00")));
    }

    /** L9 to L10: no row, so the loop does not start and TOTAL keeps its first value 0. */
    @Test
    public void anEmptyTableGivesAZeroTotal() {
        for (String choice : new String[] {"N", "Y", ""}) {
            assertEquals(new VendorListing(List.of(), new BigDecimal("0.00")), list(choice, List.of()));
        }
    }

    /** L11 to L12: rows, but none selected. */
    @Test
    public void onlyVendorsOnHoldGiveAZeroTotal() {
        VendorListing listing = list("N", List.of(vendor(1, "H", "10.00"), vendor(2, "", "20.00")));
        assertEquals(List.of(), listing.vendors());
        assertTotal("0.00", listing);
    }

    /** L24: LR is on, so TOTAL starts at 0 again: 7.00 and not 14.00. A new balance is seen the next time. */
    @Test
    public void everyRunStartsAgain() {
        InMemoryVendorRepository table = table(EVERY_STATUS);
        VendorListingService service = new VendorListingService(table);
        VendorListing first = service.list(VendorSelection.ACTIVE_ONLY);
        assertEquals(first, service.list(VendorSelection.ACTIVE_ONLY));
        assertTotal("7.00", first);
        table.add(vendor(7, "A", "0.50"));
        assertTotal("7.50", service.list(VendorSelection.ACTIVE_ONLY));
    }

    /** L12 is only reached inside the loop: without rows a missing PALL does no harm. */
    @Test
    public void aMissingChoiceIsNotNoticedWithoutVendors() {
        assertTotal("0.00", new VendorListingService(table(List.of())).list(VendorSelection.NOT_GIVEN));
    }

    /**
     * L11 to L12: a vendor that is not active needs PALL, which is a run-time error. For an active vendor the source
     * does not show whether PALL is needed; that Java fails there too is a choice of the Java, not proven RPG.
     */
    @Test
    public void aMissingChoiceFailsAtTheFirstVendor() {
        for (String status : new String[] {"H", "A"}) {
            VendorListingService service = new VendorListingService(table(List.of(vendor(1, status, "1.00"))));
            assertThrows(status, IllegalStateException.class, () -> service.list(VendorSelection.NOT_GIVEN));
        }
    }
}
