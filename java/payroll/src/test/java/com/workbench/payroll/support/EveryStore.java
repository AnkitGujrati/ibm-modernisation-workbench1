package com.workbench.payroll.support;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.model.LedgerTransaction;
import com.workbench.payroll.model.PayRecord;
import com.workbench.payroll.model.TimeCard;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.After;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

/**
 * Runs every test of a subclass twice, with the same expected values: on the in-memory tables and on H2 through JDBC.
 * That is what shows that the two versions give the same results.
 */
@RunWith(Parameterized.class)
public abstract class EveryStore {
    public enum Store { MEMORY, H2 }

    protected static final int WEEK = 202651;
    protected static final LocalDate JOB_DATE = LocalDate.of(2026, 12, 24);

    @Parameter
    public Store store;

    protected PayrollTables db;

    @Parameters(name = "{0}")
    public static Object[] stores() {
        return Store.values();
    }

    @Before
    public void openTables() {
        db = store == Store.MEMORY ? new MemoryTables() : H2Tables.open();
    }

    @After
    public void closeTables() {
        if (db != null) {
            db.close();
        }
    }

    protected static BigDecimal dec(String value) {
        return new BigDecimal(value);
    }

    protected static Employee hourly(int number, String rate) {
        return new Employee(number, "EMPLOYEE " + number, "HR", dec(rate), "A", "H", dec("0.00"));
    }

    protected static Employee salaried(int number, String salary) {
        return new Employee(number, "EMPLOYEE " + number, "IT", dec("0.00"), "A", "S", dec(salary));
    }

    protected static TimeCard card(int employee, int week, String hours, String overtime, String status) {
        return new TimeCard(employee, week, dec(hours), dec(overtime), status);
    }

    protected static PayRecord pay(int employee, int week, String gross, String tax, String net) {
        return new PayRecord(employee, week, dec(gross), dec(tax), dec(net));
    }

    protected static LedgerTransaction posting(int account, String amount) {
        return new LedgerTransaction(account, JOB_DATE, dec(amount), "PAY", WEEK);
    }

    protected void openAccounts() {
        db.add(new LedgerAccount(600000, "WAGES", "A"));
        db.add(new LedgerAccount(230000, "TAX PAYABLE", "A"));
        db.add(new LedgerAccount(100000, "BANK", "A"));
    }
}
