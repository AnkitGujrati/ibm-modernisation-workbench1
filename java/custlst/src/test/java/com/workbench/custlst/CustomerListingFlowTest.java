package com.workbench.custlst;

import static com.workbench.custlst.support.Customers.SAMPLE_PAGE;
import static com.workbench.custlst.support.Customers.customer;
import static com.workbench.custlst.support.Customers.sample;
import static com.workbench.custlst.support.Customers.table;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.print.CustomerListingPrinter;
import com.workbench.custlst.print.DateOrder;
import com.workbench.custlst.print.PageSettings;
import com.workbench.custlst.print.PrintedPage;
import com.workbench.custlst.repository.CustomerRepository;
import com.workbench.custlst.repository.RepositoryException;
import com.workbench.custlst.service.CustomerListingService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** The whole flow from the customer table to the printed page. It writes no table, so there are no changed rows. */
public class CustomerListingFlowTest {
    private static final PageSettings SETTINGS =
            new PageSettings(LocalDate.of(2027, 1, 5), DateOrder.MONTH_DAY_YEAR, 66, 60);

    private static List<PrintedPage> report(CustomerRepository customers) {
        return new CustomerListingPrinter(SETTINGS).print(new CustomerListingService(customers).list());
    }

    private static List<Customer> rows(CustomerRepository customers) {
        List<Customer> rows = new ArrayList<>();
        customers.forEach(rows::add);
        return rows;
    }

    @Test
    public void fromTheTableToThePageWithoutChangingTheTable() {
        CustomerRepository customers = table(sample());
        List<Customer> before = rows(customers);
        assertEquals(6, before.size());
        assertEquals(List.of(new PrintedPage(SAMPLE_PAGE)), report(customers));
        assertEquals("the same report again, from page 1", List.of(new PrintedPage(SAMPLE_PAGE)), report(customers));
        assertEquals(before, rows(customers));
    }

    /**
     * CUSTLST-R18: the read fails after two customers. The RPG can leave a report without a total; that rule says it
     * can, not that it must. The Java gives an error and no report. No table is changed, so nothing needs repair.
     */
    @Test
    public void aReadThatFailsHalfwayGivesAnErrorAndNoReport() {
        CustomerRepository failing = action -> {
            action.accept(customer(1, "EST", "1.00"));
            action.accept(customer(2, "WST", "2.00"));
            throw new RepositoryException("stopped by the test");
        };
        assertThrows(RepositoryException.class, () -> report(failing));
    }
}
