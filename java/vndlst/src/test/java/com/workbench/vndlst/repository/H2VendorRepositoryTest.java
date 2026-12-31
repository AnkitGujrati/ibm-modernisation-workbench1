package com.workbench.vndlst.repository;

import static com.workbench.vndlst.support.Vendors.SAMPLE_PAGE;
import static com.workbench.vndlst.support.Vendors.sample;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.vndlst.model.Vendor;
import com.workbench.vndlst.print.DateOrder;
import com.workbench.vndlst.print.PageSettings;
import com.workbench.vndlst.print.PrintedPage;
import com.workbench.vndlst.print.VendorListingPrinter;
import com.workbench.vndlst.repository.jdbc.JdbcVendorRepository;
import com.workbench.vndlst.service.VendorListingService;
import com.workbench.vndlst.service.VendorSelection;
import com.workbench.vndlst.support.H2Vendors;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** The JDBC repository on a real SQL database, H2. It has not run on Db2 for i. */
public class H2VendorRepositoryTest {
    private H2Vendors database;
    private VendorRepository vendors;

    @Before
    public void open() {
        database = H2Vendors.open();
        vendors = new JdbcVendorRepository(database.connection());
    }

    @After
    public void close() throws SQLException {
        if (database != null) {
            database.close();
        }
    }

    private List<Vendor> read() {
        List<Vendor> read = new ArrayList<>();
        vendors.forEach(read::add);
        return read;
    }

    /** VNDLST L8 to L9, and the sizes of VENDMAST.pf. */
    @Test
    public void rowsComeBackCompleteAndInOrderOfNumber() throws SQLException {
        Vendor largest = new Vendor(99999, "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234", "H", new BigDecimal("999999999.99"));
        Vendor blank = new Vendor(100, "", "", new BigDecimal("-0.01"));
        Vendor small = new Vendor(9, " Acme", "a", new BigDecimal("0.00"));
        database.add(largest);
        database.add(blank);
        database.add(small);
        assertEquals(List.of(small, blank, largest), read());
    }

    @Test
    public void anEmptyTableGivesNoVendors() {
        assertEquals(List.of(), read());
    }

    @Test
    public void theReportFromTheDatabaseIsTheSameAndChangesNothing() throws SQLException {
        for (Vendor vendor : sample()) {
            database.add(vendor);
        }
        List<String> before = database.rows();
        PageSettings settings = new PageSettings(LocalDate.of(2027, 1, 5), DateOrder.MONTH_DAY_YEAR, 66, 60);
        List<PrintedPage> pages = new VendorListingPrinter(settings)
                .print(new VendorListingService(vendors).list(VendorSelection.ACTIVE_ONLY));
        assertEquals(List.of(new PrintedPage(SAMPLE_PAGE)), pages);
        assertEquals(4, before.size());
        assertEquals(before, database.rows());
    }

    @Test
    public void aMissingTableIsAnError() throws SQLException {
        database.execute("DROP TABLE VENDMAST");
        assertThrows(RepositoryException.class, this::read);
    }
}
