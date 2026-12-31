package com.workbench.custlst.support;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.repository.memory.InMemoryCustomerRepository;
import java.math.BigDecimal;
import java.util.List;

/** Customers for the tests, and the lines that CUSRPT.prtf prints for the sample. */
public final class Customers {
    /** CUSRPT.prtf lines 2 to 7: columns 2, 60 (edit code Y), 75 and 80, for job date 5 January 2027. */
    public static final String HEADING =
            " Customer listing                                           1/05/27       Page 0001";
    /** CUSRPT.prtf lines 9 to 13: columns 2, 20, 53, 68 and 77. */
    public static final String TITLES =
            " Customer number   Customer name                    Sales region   Status   Open balance";

    /**
     * The sample in full. The first customer is on line 3 + 2 + 1 + 1 = 7, a total is two lines below the last line.
     * A customer (CUSRPT.prtf lines 15 to 20) has the number up to column 8, the name in 20, the region in 53, the
     * status in 68 and the balance up to column 90, or 91 for its minus sign. A region total (lines 21 to 25) has its
     * amount up to column 46, the final total (lines 26 to 28) up to column 25.
     *
     * <p>Without a region 2.50 + 40.00 = 42.50, the approved change of CUSTLST-R08. EST -30.10 + 1,234,567.89 =
     * 1,234,537.79. Total 42.50 + 1,234,537.79 + 0.00 + 100.00 = 1,234,680.29.
     */
    public static final List<String> SAMPLE_PAGE = List.of(
            "",
            "",
            HEADING,
            "",
            TITLES,
            "",
            "       5           Acme Supply                                     A                  2.50",
            "      20           Old Paper Co                                    H                 40.00",
            "",
            " No region     Region total              42.50",
            "       7           Mango Exports                    EST                              30.10-",
            "     123           Blue Tools                       EST            A          1,234,567.89",
            "",
            " Region  EST   Region total       1,234,537.79",
            "   45678           Zero Balance                     WST            A                   .00",
            "",
            " Region  WST   Region total                .00",
            " 9999999           Last Number                      001            C                100.00",
            "",
            " Region  001   Region total             100.00",
            "",
            " Total       1,234,680.29");

    private Customers() {
    }

    public static Customer customer(int number, String region, String balance) {
        return new Customer(number, "Customer", region, "A", new BigDecimal(balance));
    }

    /** Six customers in four groups, in another order than that of the report. */
    public static List<Customer> sample() {
        return List.of(
                new Customer(9999999, "Last Number", "001", "C", new BigDecimal("100.00")),
                new Customer(45678, "Zero Balance", "WST", "A", new BigDecimal("0.00")),
                new Customer(20, "Old Paper Co", "", "H", new BigDecimal("40.00")),
                new Customer(123, "Blue Tools", "EST", "A", new BigDecimal("1234567.89")),
                new Customer(7, "Mango Exports", "EST", "", new BigDecimal("-30.10")),
                new Customer(5, "Acme Supply", "", "A", new BigDecimal("2.50")));
    }

    public static InMemoryCustomerRepository table(List<Customer> customers) {
        InMemoryCustomerRepository table = new InMemoryCustomerRepository();
        customers.forEach(table::add);
        return table;
    }
}
