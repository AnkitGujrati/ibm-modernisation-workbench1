package com.workbench.custlst.repository;

import static com.workbench.custlst.support.Customers.SAMPLE_PAGE;
import static com.workbench.custlst.support.Customers.customer;
import static com.workbench.custlst.support.Customers.sample;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.print.CustomerListingPrinter;
import com.workbench.custlst.print.DateOrder;
import com.workbench.custlst.print.PageSettings;
import com.workbench.custlst.print.PrintedPage;
import com.workbench.custlst.repository.jdbc.JdbcCustomerRepository;
import com.workbench.custlst.service.CustomerListingService;
import com.workbench.custlst.support.H2Customers;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** The JDBC repository on a real SQL database, H2. It has not run on Db2 for i. */
public class H2CustomerRepositoryTest {
    private static final String EVERY_ROW = "SELECT * FROM CUSTMAST ORDER BY CMCUST";

    private H2Customers database;

    @Before
    public void open() {
        database = H2Customers.open("OFF");
    }

    @After
    public void close() throws SQLException {
        if (database != null) {
            database.close();
        }
    }

    private static List<Customer> read(H2Customers from) {
        List<Customer> read = new ArrayList<>();
        new JdbcCustomerRepository(from.connection()).forEach(read::add);
        return read;
    }

    /** The sizes of CUSTMAST.pf lines 4, 5, 7, 9 and 10. */
    @Test
    public void rowsComeBackComplete() throws SQLException {
        Customer largest =
                new Customer(9999999, "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234", "EST", "H", new BigDecimal("999999999.99"));
        Customer blank = new Customer(100, "", "", "", new BigDecimal("-0.01"));
        Customer small = new Customer(9, " Acme", " A", "a", new BigDecimal("0.00"));
        database.add(largest);
        database.add(blank);
        database.add(small);
        assertEquals(List.of(blank, small, largest), read(database));
    }

    /**
     * CUSTLST-R02: two databases that sort text in their own way, by character code and as in a dictionary, both not
     * as code page 37 does. The customers still come in the order of the IBM i, and by number within a region.
     */
    @Test
    public void theOrderDoesNotDependOnTheTextOrderOfTheDatabase() throws SQLException {
        List<Customer> expected = List.of(customer(7, "", "1"), customer(6, "-A1", "2"), customer(5, "est", "3"),
                customer(9, "EST", "4"), customer(100, "EST", "5"), customer(1, "001", "6"));
        List<String> regions = expected.stream().map(Customer::region).toList();
        for (String textOrder : new String[] {"OFF", "ENGLISH"}) {
            try (H2Customers other = H2Customers.open(textOrder)) {
                for (int i = expected.size() - 1; i >= 0; i--) {
                    other.add(expected.get(i));
                }
                assertNotEquals("the database must sort in another way, or this test proves nothing", regions,
                        other.query("SELECT CMREGN FROM CUSTMAST ORDER BY CMREGN, CMCUST"));
                assertEquals(textOrder, expected, read(other));
            }
        }
    }

    @Test
    public void anEmptyTableGivesNoCustomers() {
        assertEquals(List.of(), read(database));
    }

    @Test
    public void theReportFromTheDatabaseIsTheSameAndChangesNothing() throws SQLException {
        for (Customer customer : sample()) {
            database.add(customer);
        }
        List<String> before = database.query(EVERY_ROW);
        PageSettings settings = new PageSettings(LocalDate.of(2027, 1, 5), DateOrder.MONTH_DAY_YEAR, 66, 60);
        CustomerRepository customers = new JdbcCustomerRepository(database.connection());
        List<PrintedPage> pages =
                new CustomerListingPrinter(settings).print(new CustomerListingService(customers).list());
        assertEquals(List.of(new PrintedPage(SAMPLE_PAGE)), pages);
        assertEquals(6, before.size());
        assertEquals(before, database.query(EVERY_ROW));
    }

    @Test
    public void aMissingTableIsAnError() throws SQLException {
        database.execute("DROP TABLE CUSTMAST");
        assertThrows(RepositoryException.class, () -> read(database));
    }
}
