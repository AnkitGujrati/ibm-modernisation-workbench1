package com.workbench.vndlst.print;

import static com.workbench.vndlst.support.Vendors.HEADING;
import static com.workbench.vndlst.support.Vendors.SAMPLE_PAGE;
import static com.workbench.vndlst.support.Vendors.TITLES;
import static com.workbench.vndlst.support.Vendors.sample;
import static com.workbench.vndlst.support.Vendors.table;
import static com.workbench.vndlst.support.Vendors.vendor;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.vndlst.model.Vendor;
import com.workbench.vndlst.service.VendorListing;
import com.workbench.vndlst.service.VendorListingService;
import com.workbench.vndlst.service.VendorSelection;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Expected lines and columns are worked out from qddssrc/VNDRPT.prtf (P = line there) and VNDLST.rpgle (L). */
public class VendorListingPrinterTest {
    private static final LocalDate JOB_DATE = LocalDate.of(2027, 1, 5);

    private static List<List<String>> print(List<Vendor> vendors, int pageLength, int overflowLine) {
        VendorListing listing = new VendorListingService(table(vendors)).list(VendorSelection.ACTIVE_ONLY);
        PageSettings settings = new PageSettings(JOB_DATE, DateOrder.MONTH_DAY_YEAR, pageLength, overflowLine);
        return new VendorListingPrinter(settings).print(listing).stream().map(PrintedPage::lines).toList();
    }

    private static List<List<String>> print(List<Vendor> vendors) {
        return print(vendors, PageSettings.DEFAULT_PAGE_LENGTH, PageSettings.DEFAULT_OVERFLOW_LINE);
    }

    /** Vendors 1 to count, each owed 1.00, so the total is the number of vendors. */
    private static List<Vendor> active(int count) {
        List<Vendor> vendors = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            vendors.add(vendor(i, "A", "1.00"));
        }
        return vendors;
    }

    /** The text on a line of the paper; the first is line 1. */
    private static String line(List<String> page, int number) {
        return page.get(number - 1);
    }

    private static String vendorLine(int number) {
        return String.format(" %5d           Vendor                           A                  1.00", number);
    }

    private static String heading(String page) {
        return HEADING.replace("0001", page);
    }

    @Test
    public void aSmallReportIsPrintedExactly() {
        assertEquals(List.of(SAMPLE_PAGE), print(sample()));
    }

    /**
     * P15 edit code Z: vendor 0 is blank and -5 has no sign. P16 to P18: 30 characters end in column 47, status in 51.
     * P18 edit code J: 9 digits, 2 commas, a point, 2 decimals and the sign fill columns 60 to 74.
     * Total: -999,999,999.99 + 0.05 + 1,000.00 = -999,998,999.94.
     */
    @Test
    public void editCodesAndFullFields() {
        List<String> page = print(List.of(
                new Vendor(99999, "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234", "A", new BigDecimal("-999999999.99")),
                vendor(0, "A", "0.05"), vendor(-5, "A", "1000.00"))).get(0);
        assertEquals("     5           Vendor                           A              1,000.00", line(page, 7));
        assertEquals("                 Vendor                           A                   .05", line(page, 8));
        assertEquals(" 99999           ABCDEFGHIJKLMNOPQRSTUVWXYZ1234   A        999,999,999.99-", line(page, 9));
        assertEquals(" Total owed     999,998,999.94-", line(page, 11));
    }

    /** P21 edit code J on 13 digits: 11 digits, 3 commas, a point, 2 decimals and the sign fill columns 14 to 31. */
    @Test
    public void theTotalLineInColumns14To31() {
        assertEquals(" Total owed  99,999,999,999.99-", totalLine("-99999999999.99"));
        assertEquals(" Total owed  99,999,999,999.99", totalLine("99999999999.99"));
        assertEquals(" Total owed             150.00-", totalLine("-150.00"));
        assertEquals(" Total owed                .00", totalLine("0"));
        assertEquals(" Total owed                .01-", totalLine("-0.01"));
    }

    private static String totalLine(String total) {
        PageSettings settings = new PageSettings(JOB_DATE, DateOrder.MONTH_DAY_YEAR, 66, 60);
        List<PrintedPage> pages =
                new VendorListingPrinter(settings).print(new VendorListing(List.of(), new BigDecimal(total)));
        return line(pages.get(0).lines(), 8);
    }

    /** L7 before the loop and L23 after it. Lines 3 + 2 + 1 = 6 after the headings, and P19 goes 2 further: line 8. */
    @Test
    public void withoutVendorsTheTotalIsOnLine8() {
        List<List<String>> expected =
                List.of(List.of("", "", HEADING, "", TITLES, "", "", " Total owed                .00"));
        assertEquals(expected, print(List.of()));
        assertEquals(expected, print(List.of(vendor(1, "H", "10.00"))));
    }

    /** Lines 7 to 60 hold 54 vendors. L23 does not look at *IN80: the total is on line 62, without new headings. */
    @Test
    public void fiftyFourVendorsAndTheTotalFillOnePage() {
        List<List<String>> pages = print(active(54));
        assertEquals(1, pages.size());
        List<String> page = pages.get(0);
        assertEquals(62, page.size());
        assertEquals(vendorLine(1), line(page, 7));
        assertEquals(vendorLine(54), line(page, 60));
        assertEquals("", line(page, 61));
        assertEquals(" Total owed              54.00", line(page, 62));
    }

    /** L13 to L17: vendor 55 finds *IN80 on, so it comes on line 7 of page 2, and the total on line 9. */
    @Test
    public void vendorFiftyFiveStartsTheSecondPage() {
        List<List<String>> pages = print(active(55));
        assertEquals(2, pages.size());
        assertEquals(60, pages.get(0).size());
        assertEquals(vendorLine(54), line(pages.get(0), 60));
        assertEquals(List.of("", "", heading("0002"), "", TITLES, "", vendorLine(55), "",
                " Total owed              55.00"), pages.get(1));
    }

    /** L15 sets *IN80 off again: page 2 also holds 54 vendors, so 108 need two pages and 109 need three. */
    @Test
    public void everyPageHoldsFiftyFourVendors() {
        List<List<String>> pages = print(active(108));
        assertEquals(2, pages.size());
        assertEquals(vendorLine(108), line(pages.get(1), 60));
        assertEquals(" Total owed             108.00", line(pages.get(1), 62));
        pages = print(active(109));
        assertEquals(3, pages.size());
        assertEquals(heading("0003"), line(pages.get(2), 3));
        assertEquals(vendorLine(109), line(pages.get(2), 7));
    }

    /** L11 to L13: *IN80 is looked at only for a selected vendor. */
    @Test
    public void vendorsLeftOutAfterAFullPageStartNoPage() {
        List<Vendor> vendors = active(54);
        vendors.add(vendor(55, "H", "5.00"));
        vendors.add(vendor(56, "", "5.00"));
        assertEquals(print(active(54)), print(vendors));
        vendors.add(vendor(57, "A", "1.00"));
        List<List<String>> pages = print(vendors);
        assertEquals(2, pages.size());
        assertEquals("*IN80 stayed on", vendorLine(57), line(pages.get(1), 7));
        assertEquals(" Total owed              55.00", line(pages.get(1), 9));
    }

    /**
     * 66 lines: the total is 2 lines below the last vendor. Last vendor on line 64: total on 66, the same page. On 65:
     * line 67, which is line 1 of the next page. On 66: line 2 of the next page. Never with headings (L23).
     */
    @Test
    public void aTotalThatDoesNotFitGoesToTheNextPageWithoutHeadings() {
        List<List<String>> pages = print(active(58), 66, 64);
        assertEquals(1, pages.size());
        assertEquals(" Total owed              58.00", line(pages.get(0), 66));

        pages = print(active(59), 66, 65);
        assertEquals(vendorLine(59), line(pages.get(0), 65));
        assertEquals(List.of(" Total owed              59.00"), pages.get(1));

        pages = print(active(60), 66, 66);
        assertEquals(vendorLine(60), line(pages.get(0), 66));
        assertEquals(List.of("", " Total owed              60.00"), pages.get(1));
    }

    /** The same when the overflow line 66 was not reached, so *IN80 is off. */
    @Test
    public void theTotalMovesOnAlsoWhenThePageIsNotFull() {
        assertEquals(List.of(" Total owed              59.00"), print(active(59), 66, 66).get(1));
    }

    private static String date(DateOrder order, int year, int month, int day) {
        PageSettings settings = new PageSettings(LocalDate.of(year, month, day), order, 66, 60);
        List<PrintedPage> pages =
                new VendorListingPrinter(settings).print(new VendorListing(List.of(), BigDecimal.ZERO));
        return line(pages.get(0).lines(), 3).substring(59, 67);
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

    /** P7: four digits with leading zeros. One vendor per page of 8 lines with overflow at 7; the total goes on. */
    @Test
    public void pageNumbersCountUpWithLeadingZeros() {
        List<List<String>> pages = print(active(12), 8, 7);
        assertEquals("12 pages with a vendor, and line 9 is line 1 of the next", 13, pages.size());
        for (int i = 1; i <= 12; i++) {
            assertEquals(heading(String.format("%04d", i)), line(pages.get(i - 1), 3));
            assertEquals(vendorLine(i), line(pages.get(i - 1), 7));
        }
        assertEquals(List.of(" Total owed              12.00"), pages.get(12));
        assertEquals("each report starts at page 1", HEADING, line(print(active(1)).get(0), 3));
    }

    /** The first vendor is on line 7, so the overflow line is from 7 to the page length. */
    @Test
    public void impossiblePageSettingsAreRefused() {
        new PageSettings(JOB_DATE, DateOrder.MONTH_DAY_YEAR, 7, 7);
        assertThrows(IllegalArgumentException.class,
                () -> new PageSettings(JOB_DATE, DateOrder.MONTH_DAY_YEAR, 66, 6));
        assertThrows(IllegalArgumentException.class,
                () -> new PageSettings(JOB_DATE, DateOrder.MONTH_DAY_YEAR, 66, 67));
    }
}
