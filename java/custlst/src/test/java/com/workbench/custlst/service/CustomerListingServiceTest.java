package com.workbench.custlst.service;

import static com.workbench.custlst.support.Customers.customer;
import static com.workbench.custlst.support.Customers.table;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.repository.RepositoryException;
import com.workbench.custlst.repository.memory.InMemoryCustomerRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * Expected values are worked out from CUSTLST.rpgle (L = line) and the field sizes in qddssrc. For customers without a
 * region they follow the approved change of CUSTLST-R08, and the comment says what the RPG gives.
 */
public class CustomerListingServiceTest {
    private static CustomerListing list(List<Customer> customers) {
        return new CustomerListingService(table(customers)).list();
    }

    /** One text per region: code, customer numbers and total; then the final total. */
    private static void assertListing(CustomerListing listing, String... expected) {
        List<String> actual = new ArrayList<>();
        for (RegionGroup group : listing.regions()) {
            actual.add("'" + group.region() + "' " + group.customers().stream().map(Customer::number).toList() + " "
                    + group.total());
        }
        actual.add("total " + listing.total());
        assertEquals(List.of(expected), actual);
    }

    /** L11 to L27 never look at CMSTAT, and L25 adds every balance: 1 + 20 + 300 + 4,000 + 50,000 + 0 = 54,321. */
    @Test
    public void everyStatusIsListedAndCounted() {
        String[] statuses = {"A", "H", "C", "", "a", "X"};
        String[] balances = {"1.00", "20.00", "300.00", "4000.00", "50000.00", "0.00"};
        List<Customer> customers = new ArrayList<>();
        for (int i = 0; i < statuses.length; i++) {
            customers.add(new Customer(i + 1, "Customer", "EST", statuses[i], new BigDecimal(balances[i])));
        }
        CustomerListing listing = list(customers);
        assertListing(listing, "'EST' [1, 2, 3, 4, 5, 6] 54321.00", "total 54321.00");
        assertEquals("the rows are unchanged", customers, listing.regions().get(0).customers());
    }

    /**
     * L9, L10 and CUSTML1.lf line 3, in code page 37: blank, blank in front, sign, small letters, capitals, digits.
     * Total 1 + 2 + 4 + 8 + 16 + 32 = 63.
     */
    @Test
    public void regionsComeInTheOrderOfCodePage37() {
        assertListing(
                list(List.of(customer(1, "001", "32"), customer(2, "EST", "16"), customer(3, "est", "8"),
                        customer(4, "-A1", "4"), customer(5, " A", "2"), customer(6, "", "1"))),
                "'' [6] 1.00", "' A' [5] 2.00", "'-A1' [4] 4.00", "'est' [3] 8.00", "'EST' [2] 16.00",
                "'001' [1] 32.00", "total 63.00");
    }

    /** CUSTML1.lf line 4: CMCUST is packed 7.0, so by number and not as text. */
    @Test
    public void customersComeByNumberWithinARegion() {
        assertListing(
                list(List.of(customer(1000000, "EST", "1"), customer(20, "EST", "1"), customer(3, "WST", "1"),
                        customer(9, "EST", "1"), customer(0, "EST", "1"), customer(-5, "EST", "1"),
                        customer(100, "EST", "1"))),
                "'EST' [-5, 0, 9, 20, 100, 1000000] 6.00", "'WST' [3] 1.00", "total 7.00");
    }

    /** CUSTMAST.pf line 2: UNIQUE. */
    @Test
    public void aCustomerNumberExistsOnce() {
        InMemoryCustomerRepository table = table(List.of(customer(7, "EST", "1")));
        assertThrows(RepositoryException.class, () -> table.add(customer(7, "WST", "2")));
    }

    /** L13 to L18: no total before the first region. L28 to L30: one after the last. 1.00 + 2.00 = 3.00. */
    @Test
    public void oneRegionHasOneTotal() {
        assertListing(list(List.of(customer(1, "EST", "1.00"), customer(2, "EST", "2.00"))),
                "'EST' [1, 2] 3.00", "total 3.00");
    }

    /**
     * L15 comes before L25, so customer 3, the first of WST, is not in the total of EST; L40 starts WST at zero.
     * EST 1 + 20 = 21, WST 300 + 4,000 = 4,300, 001 50,000, L39 together 54,321.
     */
    @Test
    public void theFirstCustomerOfTheNextRegionCountsInTheNextRegion() {
        assertListing(
                list(List.of(customer(1, "EST", "1"), customer(2, "EST", "20"), customer(3, "WST", "300"),
                        customer(4, "WST", "4000"), customer(5, "001", "50000"))),
                "'EST' [1, 2] 21.00", "'WST' [3, 4] 4300.00", "'001' [5] 50000.00", "total 54321.00");
    }

    /**
     * CUSTLST-R08, changed: 40.00 + 2.50 = 42.50 without a region, and EST and WST have only their own balances. The
     * RPG gives EST 142.50, WST 5.00 and the same total of 147.50.
     */
    @Test
    public void customersWithoutARegionHaveATotalOfTheirOwn() {
        CustomerListing listing = list(List.of(customer(1, "EST", "100.00"), customer(2, "", "40.00"),
                customer(3, "WST", "5.00"), customer(4, "", "2.50")));
        assertListing(listing, "'' [2, 4] 42.50", "'EST' [1] 100.00", "'WST' [3] 5.00", "total 147.50");
        assertEquals(List.of(true, false, false),
                listing.regions().stream().map(RegionGroup::isWithoutRegion).toList());
    }

    /** CUSTLST-R09, changed: 40.00 + 2.50 = 42.50 is also the final total. The RPG gives no region total and .00. */
    @Test
    public void withoutAnyRegionTheFinalTotalStillCounts() {
        assertListing(list(List.of(customer(1, "", "40.00"), customer(2, "", "2.50"))),
                "'' [1, 2] 42.50", "total 42.50");
    }

    /** CUSTLST-R08: ' A' in a field of three characters is not blank (L13), so it is a region like any other. */
    @Test
    public void aRegionThatStartsWithABlankIsARegion() {
        CustomerListing listing = list(List.of(customer(1, " A", "1.00"), customer(2, "A", "2.00")));
        assertListing(listing, "' A' [1] 1.00", "'A' [2] 2.00", "total 3.00");
        assertEquals(false, listing.regions().get(0).isWithoutRegion());
    }

    /** L25 and L39: EST 10.00 - 30.10 = -20.10, WST -5.00, together -25.10. A zero balance changes nothing. */
    @Test
    public void negativeBalancesLowerTheTotals() {
        assertListing(
                list(List.of(customer(1, "EST", "10.00"), customer(2, "EST", "-30.10"), customer(3, "EST", "0.00"),
                        customer(4, "WST", "-5.00"))),
                "'EST' [1, 2, 3] -20.10", "'WST' [4] -5.00", "total -25.10");
    }

    /** L5, L6 and CMBAL all have two decimals, so cents add up exactly: 3 x 0.01 + 0.99 = 1.02; + 0.99 = 2.01. */
    @Test
    public void centsAreNotRounded() {
        assertListing(
                list(List.of(customer(1, "EST", "0.01"), customer(2, "EST", "0.01"), customer(3, "EST", "0.01"),
                        customer(4, "EST", "0.99"), customer(5, "WST", "0.99"))),
                "'EST' [1, 2, 3, 4] 1.02", "'WST' [5] 0.99", "total 2.01");
    }

    /** The region totals and the final total, for customers numbered from 1 in the order of the arguments. */
    private static List<String> totals(List<Customer> customers) {
        CustomerListing listing = list(customers);
        List<String> totals = new ArrayList<>();
        listing.regions().forEach(group -> totals.add(group.region() + " " + group.total()));
        totals.add("total " + listing.total());
        return totals;
    }

    /** Adds customers of 999,999,999.99 each, and then the given amounts. */
    private static List<Customer> large(List<Customer> before, String region, int count, String sign, String... more) {
        List<Customer> customers = new ArrayList<>(before);
        for (int i = 0; i < count; i++) {
            customers.add(customer(customers.size() + 1, region, sign + "999999999.99"));
        }
        for (String amount : more) {
            customers.add(customer(customers.size() + 1, region, amount));
        }
        return customers;
    }

    /** L5 and L6: 13 digits. 100 x 999,999,999.99 = 99,999,999,999.00, and + 0.99 is the largest total that fits. */
    @Test
    public void theLargestTotalFits() {
        assertEquals(List.of("EST 99999999999.99", "total 99999999999.99"),
                totals(large(List.of(), "EST", 100, "", "0.99")));
        assertEquals(List.of("EST -99999999999.99", "total -99999999999.99"),
                totals(large(List.of(), "EST", 100, "-", "-0.99")));
    }

    /**
     * L25, fixed-format ADD into 13 digits: 101 x 999,999,999.99 = 100,999,999,998.99 loses its first digits and gives
     * 999,999,998.99. The negative total loses the same digits and keeps its sign.
     */
    @Test
    public void aRegionTotalThatIsTooLargeLosesItsFirstDigits() {
        assertEquals(List.of("EST 999999998.99", "total 999999998.99"), totals(large(List.of(), "EST", 101, "")));
        assertEquals(List.of("EST -999999998.99", "total -999999998.99"), totals(large(List.of(), "EST", 101, "-")));
    }

    /** L39: 60 x 999,999,999.99 = 59,999,999,999.40, twice = 119,999,999,998.80, of which 19,999,999,998.80 is left. */
    @Test
    public void aFinalTotalThatIsTooLargeLosesItsFirstDigits() {
        assertEquals(List.of("EST 59999999999.40", "WST 59999999999.40", "total 19999999998.80"),
                totals(large(large(List.of(), "EST", 60, ""), "WST", 60, "")));
    }

    /**
     * L25: the digits are lost at the ADD, not at the end. 99,999,999,999.00 + 1.00 becomes 0.00, and 0.00 - 5.00 =
     * -5.00. Cutting only the sum of 99,999,999,995.00 would change nothing.
     */
    @Test
    public void theDigitsOfARegionAreLostAtEachAddition() {
        assertEquals(List.of("EST -5.00", "total -5.00"), totals(large(List.of(), "EST", 100, "", "1.00", "-5.00")));
    }

    /** L39, the same for the final total: 99,999,999,999.00 + 1.00 becomes 0.00, and 0.00 - 5.00 = -5.00. */
    @Test
    public void theDigitsOfTheFinalTotalAreLostAtEachAddition() {
        List<Customer> customers = large(List.of(), "EST", 100, "");
        customers.add(customer(101, "WST", "1.00"));
        customers.add(customer(102, "001", "-5.00"));
        assertEquals(List.of("EST 99999999999.00", "WST 1.00", "001 -5.00", "total -5.00"), totals(customers));
    }

    /**
     * L39 adds RGNBAL after it lost its digits: 999,999,998.99 - (999,999,999.99 + 0.01) = -1.01. All balances
     * together would be 99,999,999,998.99, which fits.
     */
    @Test
    public void aRegionTotalGoesIntoTheFinalTotalWithoutItsLostDigits() {
        assertEquals(List.of("EST 999999998.99", "WST -1000000000.00", "total -1.01"),
                totals(large(large(List.of(), "EST", 101, ""), "WST", 1, "-", "-0.01")));
    }

    /**
     * CUSTLST-R08 with R12: without a region 99,999,999,999.00 + 0.99 fits. EST starts at zero: 1.00 - 5.00 = -4.00.
     * Total 99,999,999,995.99. The RPG adds all to one field: 0.99 after customer 102, and -4.01 at the end.
     */
    @Test
    public void customersWithoutARegionDoNotFillTheTotalOfTheNextRegion() {
        assertEquals(List.of(" 99999999999.99", "EST -4.00", "total 99999999995.99"),
                totals(large(large(List.of(), "", 100, "", "0.99"), "EST", 0, "", "1.00", "-5.00")));
    }

    /** L10 to L11: no row, so the loop does not start; L28 is false and TOTBAL keeps its first value 0. */
    @Test
    public void anEmptyTableGivesAZeroTotal() {
        assertListing(list(List.of()), "total 0.00");
    }

    /** L33: LR is on, so both totals start at 0 again: 3.00 and not 6.00. A new customer is seen the next time. */
    @Test
    public void everyRunStartsAgain() {
        InMemoryCustomerRepository table = table(List.of(customer(1, "EST", "1.00"), customer(2, "WST", "2.00")));
        CustomerListingService service = new CustomerListingService(table);
        CustomerListing first = service.list();
        assertEquals(first, service.list());
        assertListing(first, "'EST' [1] 1.00", "'WST' [2] 2.00", "total 3.00");
        table.add(customer(3, "EST", "0.50"));
        assertListing(service.list(), "'EST' [1, 3] 1.50", "'WST' [2] 2.00", "total 3.50");
    }
}
