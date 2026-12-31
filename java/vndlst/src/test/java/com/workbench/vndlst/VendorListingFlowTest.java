package com.workbench.vndlst;

import static com.workbench.vndlst.support.Vendors.SAMPLE_PAGE;
import static com.workbench.vndlst.support.Vendors.sample;
import static com.workbench.vndlst.support.Vendors.table;
import static com.workbench.vndlst.support.Vendors.vendor;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.vndlst.model.Vendor;
import com.workbench.vndlst.print.DateOrder;
import com.workbench.vndlst.print.PageSettings;
import com.workbench.vndlst.print.PrintedPage;
import com.workbench.vndlst.print.VendorListingPrinter;
import com.workbench.vndlst.repository.RepositoryException;
import com.workbench.vndlst.repository.VendorRepository;
import com.workbench.vndlst.service.VendorListingService;
import com.workbench.vndlst.service.VendorSelection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** The whole flow from the vendor table to the printed page. The flow writes no table, so there are no changed rows. */
public class VendorListingFlowTest {
    private static final PageSettings SETTINGS =
            new PageSettings(LocalDate.of(2027, 1, 5), DateOrder.MONTH_DAY_YEAR, 66, 60);

    private static List<PrintedPage> report(VendorRepository vendors) {
        return new VendorListingPrinter(SETTINGS)
                .print(new VendorListingService(vendors).list(VendorSelection.ofCode("N")));
    }

    private static List<Vendor> rows(VendorRepository vendors) {
        List<Vendor> rows = new ArrayList<>();
        vendors.forEach(rows::add);
        return rows;
    }

    @Test
    public void fromTheTableToThePageWithoutChangingTheTable() {
        VendorRepository vendors = table(sample());
        List<Vendor> before = rows(vendors);
        assertEquals(List.of(new PrintedPage(SAMPLE_PAGE)), report(vendors));
        assertEquals("the same report again, from page 1", List.of(new PrintedPage(SAMPLE_PAGE)), report(vendors));
        assertEquals(before, rows(vendors));
    }

    /**
     * VNDLST-R14: the read fails after two vendors. The RPG can leave a report without a total; that rule says it can,
     * not that it must. The Java gives an error and no report. No table is changed, so nothing needs repair.
     */
    @Test
    public void aReadThatFailsHalfwayGivesAnErrorAndNoReport() {
        VendorRepository failing = action -> {
            action.accept(vendor(1, "A", "1.00"));
            action.accept(vendor(2, "A", "2.00"));
            throw new RepositoryException("stopped by the test");
        };
        assertThrows(RepositoryException.class, () -> report(failing));
    }
}
