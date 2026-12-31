package com.workbench.custlst.print;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.service.CustomerListing;
import com.workbench.custlst.service.RegionGroup;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/** Puts the customer listing on pages, with the lines and columns of printer file CUSRPT. */
public class CustomerListingPrinter {
    /** The line of the first customer below the headings. */
    static final int FIRST_CUSTOMER_LINE = 7;

    private static final int HEADING_LINE = 3;
    private static final int BALANCE_WIDTH = 15;
    private static final int TOTAL_WIDTH = 18;
    /** The page number has four digits. */
    private static final int PAGE_NUMBER_CAPACITY = 10_000;

    private final PageSettings settings;

    public CustomerListingPrinter(PageSettings settings) {
        this.settings = settings;
    }

    /**
     * CUSTLST-R15: only a customer line can start a page with headings. A total goes two lines below the last line, and
     * if that does not fit on the page it goes to the next page without headings.
     */
    public List<PrintedPage> print(CustomerListing listing) {
        Paper paper = new Paper(settings.pageLength(), settings.overflowLine());
        boolean firstCustomer = true;
        for (RegionGroup group : listing.regions()) {
            for (Customer customer : group.customers()) {
                // CUSTLST-R13: headings before the first customer. CUSTLST-R14: and when any line, also a region total,
                // has filled the page.
                if (firstCustomer || paper.isFull()) {
                    printHeadings(paper);
                    firstCustomer = false;
                }
                paper.moveDown(1);
                paper.print(customerLine(customer));
            }
            // CUSTLST-R05, CUSTLST-R06: after the last customer of every region, also the last region.
            paper.moveDown(2);
            paper.print(regionTotalLine(group));
        }
        // CUSTLST-R10: the report ends with the total. CUSTLST-R16: without any customer this is the only line. Assumed
        // is line 2 of the page, two lines below the edge, as for a total that moves to the next page.
        paper.moveDown(2);
        paper.print(totalLine(listing.total()));
        return paper.pages();
    }

    /**
     * CUSTLST-R13: the job date, the page number and the column titles.
     *
     * <p>CUSTLST-R15: if a region total has just gone to line 1 or 2 of a new page, the headings go below it on that
     * same page.
     */
    private void printHeadings(Paper paper) {
        paper.skipTo(HEADING_LINE);
        String date = EditCodes.y(settings.dateOrder().format(settings.jobDate()));
        String pageNumber = String.format(Locale.ROOT, "%04d", paper.pageCount() % PAGE_NUMBER_CAPACITY);
        paper.print(new LineText()
                .put(2, "Customer listing").put(60, date).put(75, "Page").put(80, pageNumber).toString());
        paper.moveDown(2);
        paper.print(new LineText()
                .put(2, "Customer number").put(20, "Customer name").put(53, "Sales region").put(68, "Status")
                .put(77, "Open balance").toString());
        paper.moveDown(1);
    }

    /** CUSTLST-R03: the values of the customer, unchanged. CUSTLST-R11: a minus sign stands after the amount. */
    private static String customerLine(Customer customer) {
        return new LineText()
                .put(2, EditCodes.z(customer.number(), 7))
                .put(20, customer.name())
                .put(53, customer.region())
                .put(68, customer.status())
                .put(77, EditCodes.j(customer.balance(), BALANCE_WIDTH))
                .toString();
    }

    /** CUSTLST-R05. CUSTLST-R08, changed: 'No region' takes the place of the word Region and the code. */
    private static String regionTotalLine(RegionGroup group) {
        LineText line = new LineText();
        if (group.isWithoutRegion()) {
            line.put(2, "No region");
        } else {
            line.put(2, "Region").put(10, group.region());
        }
        return line.put(16, "Region total").put(30, EditCodes.j(group.total(), TOTAL_WIDTH)).toString();
    }

    /** CUSTLST-R10: the total is not below the other amounts, and the number of customers is not printed. */
    private static String totalLine(BigDecimal total) {
        return new LineText().put(2, "Total").put(9, EditCodes.j(total, TOTAL_WIDTH)).toString();
    }
}
