package com.workbench.payroll.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.Test;

/** The largest value of every DDS field fits; one step more is refused instead of being stored wrongly. */
public class FieldSizesTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 24);

    private static BigDecimal dec(String value) {
        return new BigDecimal(value);
    }

    private static void refused(Runnable work) {
        assertThrows(FieldOverflowException.class, work::run);
    }

    private static Employee employee(int number, String name, String dept, String rate, String status, String type,
            String salary) {
        return new Employee(number, name, dept, dec(rate), status, type, dec(salary));
    }

    /** EMPMAST.pf: 7P0, 30A, 3A, 7P2, 1A, 1A, 9P2. */
    @Test
    public void employee() {
        String name = "N".repeat(30);
        Employee largest = employee(9999999, name, "ABC", "99999.99", "A", "H", "9999999.99");
        assertEquals(name, largest.name());
        assertEquals(dec("-99999.99"), employee(1, "", "", "-99999.99", "", "", "0").hourlyRate());
        refused(() -> employee(10000000, "", "", "0", "", "", "0"));
        refused(() -> employee(1, name + "N", "", "0", "", "", "0"));
        refused(() -> employee(1, "", "ABCD", "0", "", "", "0"));
        refused(() -> employee(1, "", "", "100000.00", "", "", "0"));
        refused(() -> employee(1, "", "", "0.001", "", "", "0"));
        refused(() -> employee(1, "", "", "0", "AB", "", "0"));
        refused(() -> employee(1, "", "", "0", "", "HS", "0"));
        refused(() -> employee(1, "", "", "0", "", "", "10000000.00"));
    }

    /** TIMECARD.pf: 7P0, 6P0, 5P2, 5P2, 1A. */
    @Test
    public void timeCard() {
        assertEquals(dec("999.99"), new TimeCard(9999999, 999999, dec("999.99"), dec("-999.99"), "A").normalHours());
        refused(() -> new TimeCard(10000000, 1, dec("0"), dec("0"), "A"));
        refused(() -> new TimeCard(1, 1000000, dec("0"), dec("0"), "A"));
        refused(() -> new TimeCard(1, 1, dec("1000.00"), dec("0"), "A"));
        refused(() -> new TimeCard(1, 1, dec("0"), dec("0.001"), "A"));
        refused(() -> new TimeCard(1, 1, dec("0"), dec("0"), "AA"));
    }

    /** PAYHIST.pf: 7P0, 6P0 and three times 9P2. */
    @Test
    public void payRecord() {
        assertEquals(dec("9999999.99"),
                new PayRecord(9999999, 999999, dec("9999999.99"), dec("9999999.99"), dec("9999999.99")).net());
        refused(() -> new PayRecord(1, 1, dec("10000000.00"), dec("0"), dec("0")));
        refused(() -> new PayRecord(1, 1, dec("0"), dec("10000000.00"), dec("0")));
        refused(() -> new PayRecord(1, 1, dec("0"), dec("0"), dec("-10000000.00")));
    }

    /** GLTRAN.pf: 6P0, 11P2, 3A, 7P0. GLACCT.pf: 6P0, 30A, 1A. */
    @Test
    public void ledger() {
        assertEquals(dec("999999999.99"),
                new LedgerTransaction(999999, DAY, dec("999999999.99"), "PAY", 9999999).amount());
        refused(() -> new LedgerTransaction(1000000, DAY, dec("1"), "PAY", 1));
        refused(() -> new LedgerTransaction(1, DAY, dec("1000000000.00"), "PAY", 1));
        refused(() -> new LedgerTransaction(1, DAY, dec("1"), "PAYS", 1));
        refused(() -> new LedgerTransaction(1, DAY, dec("1"), "PAY", 10000000));
        refused(() -> new LedgerAccount(1000000, "", "A"));
        refused(() -> new LedgerAccount(1, "N".repeat(31), "A"));
        refused(() -> new LedgerAccount(1, "", "AC"));
    }

    /** AUDITLOG.pf: 7P0, 11P2, 11P2, L, 10A, 10A. */
    @Test
    public void auditRecord() {
        assertEquals("ACTION7890",
                new AuditRecord(9999999, dec("0"), dec("0"), DAY, "ACTION7890", "USERNAME10").action());
        refused(() -> new AuditRecord(10000000, dec("0"), dec("0"), DAY, "", ""));
        refused(() -> new AuditRecord(1, dec("0"), dec("0"), DAY, "ACTION78901", ""));
        refused(() -> new AuditRecord(1, dec("0"), dec("0"), DAY, "", "USERNAME101"));
    }

    /** Blanks at the end of a fixed-length field have no meaning; blanks at the start do. */
    @Test
    public void trailingBlanksDoNotCount() {
        assertEquals(employee(1, "ANNA", "HR", "1.00", "A", "S", "0"),
                employee(1, "ANNA" + " ".repeat(26), "HR ", "1", "A", "S", "0.00"));
        assertEquals(" ANNA", employee(1, " ANNA", "", "0", "", "", "0").name());
    }
}
