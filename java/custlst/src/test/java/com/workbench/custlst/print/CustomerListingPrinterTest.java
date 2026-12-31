package com.workbench.custlst.print;

import static com.workbench.custlst.support.Customers.HEADING;
import static com.workbench.custlst.support.Customers.SAMPLE_PAGE;
import static com.workbench.custlst.support.Customers.TITLES;
import static com.workbench.custlst.support.Customers.customer;
import static com.workbench.custlst.support.Customers.sample;
import static com.workbench.custlst.support.Customers.table;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.service.CustomerListing;
import com.workbench.custlst.service.CustomerListingService;
import com.workbench.custlst.service.RegionGroup;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Expected lines and columns are worked out from qddssrc/CUSRPT.prtf (P = line there) and CUSTLST.rpgle (L). */
public class CustomerListingPrinterTest {
    private static final LocalDate JOB_DATE = LocalDate.of(2027, 1, 5);

    private static List<List<String>> print(CustomerListing listing, int pageLength, int overflowLine) {
        PageSettings settings = new PageSettings(JOB_DATE, DateOrder.MONTH_DAY_YEAR, pageLength, overflowLine);
        return new CustomerListingPrinter(settings).print(listing).stream().map(PrintedPage::lines).toList();
    }

    private static List<List<String>> print(List<Customer> customers, int overflowLine) {
        return print(new CustomerListingService(table(customers)).list(), 66, overflowLine);
    }

    private static List<List<String>> print(List<Customer> customers) {
        return print(customers, PageSettings.DEFAULT_OVERFLOW_LINE);
    }

    /** Customers numbered from 1, each with 1.00, so a total is a number of customers. */
    private static List<Customer> customers(String region, int count) {
        return with(List.of(), region, count);
    }

    private static List<Customer> with(List<Customer> before, String region, int count) {
        List<Customer> customers = new ArrayList<>(before);
        for (int i = 0; i < count; i++) {
            customers.add(customer(customers.size() + 1, region, "1.00"));
        }
        return customers;
    }

    /** The text on a line of the paper; the first is line 1. */
    private static String line(List<String> page, int number) {
        return page.get(number - 1);
    }

    private static String customerLine(int number, String region) {
        return String.format(
                " %7d           Customer                         %-3s            A                  1.00",
                number, region);
    }

    private static String regionLine(String region, String total) {
        return String.format(" Region  %-3s   Region total%19s", region, total);
    }

    private static String totalLine(String total) {
        return String.format(" Total%19s", total);
    }

    /** Lines 1 to 6 of a page. */
    private static List<String> headings(String page) {
        return List.of("", "", HEADING.replace("0001", page), "", TITLES, "");
    }

    private static List<String> page(List<String> start, String... more) {
        List<String> page = new ArrayList<>(start);
        page.addAll(List.of(more));
        return page;
    }

    @Test
    public void aSmallReportIsPrintedExactly() {
        assertEquals(List.of(SAMPLE_PAGE), print(sample()));
    }

    /** CUSTLST-R09, changed: 40.00 + 2.50 = 42.50 twice. The RPG prints no region total here, and .00 at the end. */
    @Test
    public void onlyCustomersWithoutARegion() {
        assertEquals(
                List.of(page(headings("0001"),
                        "       1           Customer                                        A                 40.00",
                        "       2           Customer                                        A                  2.50",
                        "",
                        " No region     Region total              42.50",
                        "",
                        " Total              42.50")),
                print(List.of(customer(1, "", "40.00"), customer(2, "", "2.50"))));
    }

    /**
     * CUSTLST-R08, changed: 40.00 - 40.00 = 0, and the 'No region' line is still printed. EST 100.00, total 0.00 +
     * 100.00 = 100.00. The RPG gives EST 100.00 and the same total, without a line for the first two.
     */
    @Test
    public void aNoRegionTotalOfZeroIsPrinted() {
        assertEquals(
                List.of(page(headings("0001"),
                        "       1           Customer                                        A                 40.00",
                        "       2           Customer                                        A                 40.00-",
                        "",
                        " No region     Region total                .00",
                        "       3           Customer                         EST            A                100.00",
                        "",
                        " Region  EST   Region total             100.00",
                        "",
                        " Total             100.00")),
                print(List.of(customer(1, "", "40.00"), customer(2, "", "-40.00"), customer(3, "EST", "100.00"))));
    }

    /** CUSTLST-R09, changed: the same without any region. The RPG prints only the total of .00. */
    @Test
    public void aNoRegionTotalOfZeroIsPrintedWithoutAnyRegion() {
        assertEquals(
                List.of(page(headings("0001"),
                        "       1           Customer                                        A                 40.00",
                        "       2           Customer                                        A                 40.00-",
                        "",
                        " No region     Region total                .00",
                        "",
                        " Total                .00")),
                print(List.of(customer(1, "", "40.00"), customer(2, "", "-40.00"))));
    }

    /** CUSTLST-R08: every customer has a region, so nothing differs from the RPG. WST follows on the next line. */
    @Test
    public void withoutBlankRegionsThereIsNoNoRegionLine() {
        assertEquals(
                List.of(page(headings("0001"), customerLine(1, "EST"), customerLine(2, "EST"), "",
                        " Region  EST   Region total               2.00", customerLine(3, "WST"), "",
                        " Region  WST   Region total               1.00", "", " Total               3.00")),
                print(with(customers("EST", 2), "WST", 1)));
    }

    /**
     * P16 edit code Z: customer 0 is blank and -5 has no sign. P17 to P19: 30 characters end in column 49, the region
     * is in 53 to 55, the status in 68. P20 edit code J: 9 digits, 2 commas, a point, 2 decimals and the sign fill
     * columns 77 to 91. Total: -999,999,999.99 + 0.05 + 1,000.00 = -999,998,999.94.
     */
    @Test
    public void editCodesAndFullFields() {
        List<String> page = print(List.of(
                new Customer(9999999, "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234", "EST", "H", new BigDecimal("-999999999.99")),
                customer(0, "EST", "0.05"), customer(-5, "EST", "1000.00"))).get(0);
        assertEquals("       5           Customer                         EST            A              1,000.00",
                line(page, 7));
        assertEquals("                   Customer                         EST            A                   .05",
                line(page, 8));
        assertEquals(" 9999999           ABCDEFGHIJKLMNOPQRSTUVWXYZ1234   EST            H        999,999,999.99-",
                line(page, 9));
        assertEquals(" Region  EST   Region total     999,998,999.94-", line(page, 11));
        assertEquals(" Total     999,998,999.94-", line(page, 13));
    }

    /**
     * P25 and P28, edit code J on 13 digits: 11 digits, 3 commas, a point, 2 decimals and the sign fill columns 30 to
     * 47 and 9 to 26.
     */
    @Test
    public void theTotalLinesInFull() {
        String[][] amounts = {{"-99999999999.99", "  99,999,999,999.99-"}, {"99999999999.99", "  99,999,999,999.99"},
            {"-0.01", "                .01-"}, {"0", "                .00"}, {"-150.00", "             150.00-"}};
        for (String[] amount : amounts) {
            BigDecimal total = new BigDecimal(amount[0]);
            List<Customer> customers = List.of(customer(1, "EST", "0"));
            List<String> page = print(
                    new CustomerListing(List.of(new RegionGroup("EST", customers, total)), total), 66, 60).get(0);
            assertEquals(" Region  EST   Region total" + amount[1], line(page, 9));
            assertEquals(" Total" + amount[1], line(page, 11));
        }
    }

    /** P23: the code starts in column 10, and a blank in front of it stays. */
    @Test
    public void aRegionThatStartsWithABlankIsNotNoRegion() {
        List<String> page = print(customers(" A", 1)).get(0);
        assertEquals("       1           Customer                          A             A                  1.00",
                line(page, 7));
        assertEquals(" Region   A    Region total               1.00", line(page, 9));
    }

    /** L10 to L11: no headings. P26 goes two lines down from the edge of the page; line 2 is an assumption of R16. */
    @Test
    public void withoutCustomersThereIsOnlyTheTotal() {
        assertEquals(List.of(List.of("", " Total                .00")), print(List.of()));
    }

    /**
     * Lines 7 to 60 hold 54 customers. L29 and L32 do not look at *IN80: the region total is on line 62 and the final
     * total on line 64, without new headings.
     */
    @Test
    public void fiftyFourCustomersAndBothTotalsFillOnePage() {
        List<List<String>> pages = print(customers("EST", 54));
        assertEquals(1, pages.size());
        List<String> page = pages.get(0);
        assertEquals(customerLine(1, "EST"), line(page, 7));
        assertEquals(customerLine(54, "EST"), line(page, 60));
        assertEquals(List.of("", regionLine("EST", "54.00"), "", totalLine("54.00")), page.subList(60, page.size()));
    }

    /** L20 to L24: customer 55 finds *IN80 on, so it comes on line 7 of page 2. */
    @Test
    public void customerFiftyFiveStartsTheSecondPage() {
        List<List<String>> pages = print(customers("EST", 55));
        assertEquals(2, pages.size());
        assertEquals(60, pages.get(0).size());
        assertEquals(page(headings("0002"), customerLine(55, "EST"), "", regionLine("EST", "55.00"), "",
                totalLine("55.00")), pages.get(1));
    }

    /** L22 sets *IN80 off again: page 2 also holds 54 customers, so 108 need two pages and 109 need three. */
    @Test
    public void everyPageHoldsFiftyFourCustomers() {
        List<List<String>> pages = print(customers("EST", 108));
        assertEquals(2, pages.size());
        assertEquals(customerLine(108, "EST"), line(pages.get(1), 60));
        assertEquals(totalLine("108.00"), line(pages.get(1), 64));
        pages = print(customers("EST", 109));
        assertEquals(3, pages.size());
        assertEquals(headings("0003"), pages.get(2).subList(0, 6));
        assertEquals(customerLine(109, "EST"), line(pages.get(2), 7));
    }

    /**
     * L15 comes before L20: at a change of region on a full page the total of the old region is on line 62 of that
     * page, and then the headings come for the new region.
     */
    @Test
    public void theTotalOfTheOldRegionStaysOnTheFullPage() {
        List<List<String>> pages = print(with(customers("EST", 54), "WST", 1));
        assertEquals(2, pages.size());
        assertEquals(62, pages.get(0).size());
        assertEquals(regionLine("EST", "54.00"), line(pages.get(0), 62));
        assertEquals(page(headings("0002"), customerLine(55, "WST"), "", regionLine("WST", "1.00"), "",
                totalLine("55.00")), pages.get(1));
    }

    /**
     * L38 can set *IN80 on too. 51 customers of EST end on line 57 and their total is on 59, so WST still gets line 60.
     * 52 end on line 58, the total is on 60 and fills the page.
     */
    @Test
    public void aRegionTotalCanFillThePage() {
        List<List<String>> pages = print(with(customers("EST", 51), "WST", 2));
        assertEquals(regionLine("EST", "51.00"), line(pages.get(0), 59));
        assertEquals(customerLine(52, "WST"), line(pages.get(0), 60));
        assertEquals(60, pages.get(0).size());
        assertEquals(customerLine(53, "WST"), line(pages.get(1), 7));

        pages = print(with(customers("EST", 52), "WST", 1));
        assertEquals(regionLine("EST", "52.00"), line(pages.get(0), 60));
        assertEquals(60, pages.get(0).size());
        assertEquals(page(headings("0002"), customerLine(53, "WST"), "", regionLine("WST", "1.00"), "",
                totalLine("53.00")), pages.get(1));
    }

    /** CUSTLST-R08, changed: the 'No region' total fills the page in the same way. The RPG puts EST on line 59. */
    @Test
    public void theNoRegionTotalCanFillThePage() {
        List<List<String>> pages = print(with(customers("", 52), "EST", 1));
        assertEquals(2, pages.size());
        assertEquals(" No region     Region total              52.00", line(pages.get(0), 60));
        assertEquals(customerLine(53, "EST"), line(pages.get(1), 7));
    }

    /**
     * The end of the report, 66 lines per page. The last customer is on the overflow line; the region total is 2 lines
     * further and the final total 4. Line 67 is line 1 of the next page. Never with headings (L29 and L32).
     */
    @Test
    public void totalsThatDoNotFitGoToTheNextPageWithoutHeadings() {
        assertEnd(62, 66, totalLine("56.00"));
        assertEnd(63, 65, regionLine("EST", "57.00"), totalLine("57.00"));
        assertEnd(64, 66, regionLine("EST", "58.00"), "", totalLine("58.00"));
        assertEnd(65, 65, customerLine(59, "EST"), regionLine("EST", "59.00"), "", totalLine("59.00"));
        assertEnd(66, 66, customerLine(60, "EST"), "", regionLine("EST", "60.00"), "", totalLine("60.00"));
    }

    /** Prints one region up to the overflow line, and checks the last line of page 1 and all of page 2, if any. */
    private static void assertEnd(int overflowLine, int lastLine, String last, String... nextPage) {
        List<List<String>> pages = print(customers("EST", overflowLine - 6), overflowLine);
        String message = "overflow at line " + overflowLine;
        assertEquals(message, lastLine, pages.get(0).size());
        assertEquals(message, last, line(pages.get(0), lastLine));
        List<List<String>> more = nextPage.length == 0 ? List.of() : List.of(List.of(nextPage));
        assertEquals(message, more, pages.subList(1, pages.size()));
    }

    /** With overflow at 63 or 64 the total of the old region is on line 65 or 66, and the headings on a new page. */
    @Test
    public void aRegionTotalOnTheLastLinesIsFollowedByANormalPage() {
        for (int overflowLine = 63; overflowLine <= 64; overflowLine++) {
            int count = overflowLine - 6;
            List<List<String>> pages = print(with(customers("EST", count), "WST", 1), overflowLine);
            assertEquals(2, pages.size());
            assertEquals(regionLine("EST", count + ".00"), line(pages.get(0), overflowLine + 2));
            assertEquals(page(headings("0002"), customerLine(count + 1, "WST")), pages.get(1).subList(0, 7));
        }
    }

    /**
     * The exception of CUSTLST-R15: with overflow at 65 or 66 the total of the old region is on line 1 or 2 of page 2.
     * P2 then skips to line 3 of that same page, so page 2 has the total and the headings.
     */
    @Test
    public void headingsGoBelowARegionTotalAtTheTopOfThePage() {
        List<List<String>> pages = print(with(customers("EST", 59), "WST", 1), 65);
        assertEquals(2, pages.size());
        assertEquals(customerLine(59, "EST"), line(pages.get(0), 65));
        assertEquals(65, pages.get(0).size());
        List<String> page = page(headings("0002"), customerLine(60, "WST"), "", regionLine("WST", "1.00"), "",
                totalLine("60.00"));
        page.set(0, regionLine("EST", "59.00"));
        assertEquals(page, pages.get(1));

        pages = print(with(customers("EST", 60), "WST", 1), 66);
        assertEquals(2, pages.size());
        assertEquals(66, pages.get(0).size());
        page = page(headings("0002"), customerLine(61, "WST"), "", regionLine("WST", "1.00"), "", totalLine("61.00"));
        page.set(1, regionLine("EST", "60.00"));
        assertEquals(page, pages.get(1));
    }

    /**
     * Overflow at 66 and the last customer of EST on line 65: *IN80 is still off, and the region total jumps over line
     * 66 to line 67, line 1 of page 2. Passing the overflow line counts as reaching it, so WST gets the headings.
     */
    @Test
    public void aRegionTotalThatJumpsOverTheLastLineAlsoFillsThePage() {
        List<List<String>> pages = print(with(customers("EST", 59), "WST", 54), 66);
        assertEquals(2, pages.size());
        assertEquals(65, pages.get(0).size());
        assertEquals(regionLine("EST", "59.00"), line(pages.get(1), 1));
        assertEquals(headings("0002").subList(1, 6), pages.get(1).subList(1, 6));
        assertEquals(customerLine(60, "WST"), line(pages.get(1), 7));
        assertEquals("page 2 is not full before line 66", customerLine(113, "WST"), line(pages.get(1), 60));
        assertEquals(totalLine("113.00"), line(pages.get(1), 64));
    }

    /** The final total alone can jump: 58 customers end on line 64, the region total is on 66 and the total on 68. */
    @Test
    public void theFinalTotalCanBeAloneOnTheLastPage() {
        List<List<String>> pages = print(customers("EST", 58), 66);
        assertEquals(regionLine("EST", "58.00"), line(pages.get(0), 66));
        assertEquals(List.of(List.of("", totalLine("58.00"))), pages.subList(1, pages.size()));
    }

    private static String date(DateOrder order, int year, int month, int day) {
        PageSettings settings = new PageSettings(LocalDate.of(year, month, day), order, 66, 60);
        CustomerListing listing = new CustomerListingService(table(customers("EST", 1))).list();
        return line(new CustomerListingPrinter(settings).print(listing).get(0).lines(), 3).substring(59, 67);
    }

    /** P4 to P5, edit code Y in columns 60 to 67: only a zero in the first position is blank. */
    @Test
    public void theThreeDateOrders() {
        assertEquals(" 1/05/27", date(DateOrder.MONTH_DAY_YEAR, 2027, 1, 5));
        assertEquals(" 5/01/27", date(DateOrder.DAY_MONTH_YEAR, 2027, 1, 5));
        assertEquals("27/01/05", date(DateOrder.YEAR_MONTH_DAY, 2027, 1, 5));
        assertEquals("12/31/26", date(DateOrder.MONTH_DAY_YEAR, 2026, 12, 31));
        assertEquals("31/12/26", date(DateOrder.DAY_MONTH_YEAR, 2026, 12, 31));
        assertEquals("26/12/31", date(DateOrder.YEAR_MONTH_DAY, 2026, 12, 31));
        assertEquals(" 5/12/31", date(DateOrder.YEAR_MONTH_DAY, 2005, 12, 31));
    }

    /**
     * P7: four digits with leading zeros. With 10 lines and overflow at 7 there is one customer per page. After
     * customer 12 the region total is on line 9, and the final total on line 11, line 1 of the next page.
     */
    @Test
    public void pageNumbersCountUpWithLeadingZeros() {
        List<List<String>> pages = print(new CustomerListingService(table(customers("EST", 12))).list(), 10, 7);
        assertEquals(13, pages.size());
        for (int i = 1; i <= 12; i++) {
            List<String> expected = page(headings(String.format("%04d", i)), customerLine(i, "EST"));
            assertEquals(expected, pages.get(i - 1).subList(0, 7));
        }
        assertEquals(regionLine("EST", "12.00"), line(pages.get(11), 9));
        assertEquals(List.of(totalLine("12.00")), pages.get(12));
        assertEquals("each report starts at page 1", HEADING, line(print(customers("EST", 1)).get(0), 3));
    }

    /** A choice of the Java: the first customer is on line 7, so the overflow line is from 7 to the page length. */
    @Test
    public void impossiblePageSettingsAreRefused() {
        new PageSettings(JOB_DATE, DateOrder.MONTH_DAY_YEAR, 7, 7);
        assertThrows(IllegalArgumentException.class,
                () -> new PageSettings(JOB_DATE, DateOrder.MONTH_DAY_YEAR, 66, 6));
        assertThrows(IllegalArgumentException.class,
                () -> new PageSettings(JOB_DATE, DateOrder.MONTH_DAY_YEAR, 66, 67));
    }
}
