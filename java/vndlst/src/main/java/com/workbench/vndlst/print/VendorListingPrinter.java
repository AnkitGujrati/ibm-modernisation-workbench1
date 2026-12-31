package com.workbench.vndlst.print;

import com.workbench.vndlst.model.Vendor;
import com.workbench.vndlst.service.VendorListing;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/** Puts the vendor listing on pages, with the lines and columns of printer file VNDRPT. */
public class VendorListingPrinter {
    /** The line of the first vendor below the headings. */
    static final int FIRST_VENDOR_LINE = 7;

    private static final int HEADING_LINE = 3;
    private static final int BALANCE_WIDTH = 15;
    private static final int TOTAL_WIDTH = 18;
    /** The page number has four digits. */
    private static final int PAGE_NUMBER_CAPACITY = 10_000;

    private final PageSettings settings;

    public VendorListingPrinter(PageSettings settings) {
        this.settings = settings;
    }

    public List<PrintedPage> print(VendorListing listing) {
        Paper paper = new Paper(settings.pageLength());
        // VNDLST-R09, VNDLST-R12: the headings are always printed, also without any vendor.
        printHeadings(paper);
        boolean pageFull = false;
        for (Vendor vendor : listing.vendors()) {
            // VNDLST-R10: only a next listed vendor starts a new page, so no page has headings alone.
            if (pageFull) {
                printHeadings(paper);
            }
            paper.moveDown(1);
            paper.print(vendorLine(vendor));
            pageFull = paper.line() >= settings.overflowLine();
        }
        // VNDLST-R08, VNDLST-R12: two lines below the last vendor, or on line 8 if there is none.
        // VNDLST-R11: a full page is not checked here. If two more lines do not fit on the page, the total goes to the
        // next page without headings.
        paper.moveDown(2);
        paper.print(totalLine(listing.total()));
        return paper.pages();
    }

    /** VNDLST-R09: starts a page with the job date, the page number and the column titles. */
    private void printHeadings(Paper paper) {
        paper.startPage(HEADING_LINE);
        String date = EditCodes.y(settings.dateOrder().format(settings.jobDate()));
        String pageNumber = String.format(Locale.ROOT, "%04d", paper.pageCount() % PAGE_NUMBER_CAPACITY);
        paper.print(new LineText()
                .put(2, "Vendor listing").put(60, date).put(75, "Page").put(80, pageNumber).toString());
        paper.moveDown(2);
        paper.print(new LineText()
                .put(2, "Vendor number").put(18, "Vendor name").put(51, "Status").put(60, "Amount owed").toString());
        paper.moveDown(1);
    }

    /** VNDLST-R04: the values of the vendor, unchanged. VNDLST-R06: a minus sign stands after the amount. */
    private static String vendorLine(Vendor vendor) {
        return new LineText()
                .put(2, EditCodes.z(vendor.number(), 5))
                .put(18, vendor.name())
                .put(51, vendor.status())
                .put(60, EditCodes.j(vendor.balance(), BALANCE_WIDTH))
                .toString();
    }

    /** VNDLST-R08: the total is not below the amounts, and the number of vendors is not printed. */
    private static String totalLine(BigDecimal total) {
        return new LineText().put(2, "Total owed").put(14, EditCodes.j(total, TOTAL_WIDTH)).toString();
    }
}
