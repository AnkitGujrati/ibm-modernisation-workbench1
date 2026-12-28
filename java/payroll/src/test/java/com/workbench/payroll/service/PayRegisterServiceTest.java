package com.workbench.payroll.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.repository.LedgerTransactionRepository;
import com.workbench.payroll.support.EveryStore;
import com.workbench.payroll.support.InjectedFailure;
import com.workbench.payroll.support.InjectedFailure.Moment;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Expected values worked out from PAYREG.rpgle, PAYRPT.prtf, GLPOST.rpgle and PAYHIST.pf. */
public class PayRegisterServiceTest extends EveryStore {
    private final List<PayRegisterReport> printed = new ArrayList<>();

    private PayRegisterReport register(int week) {
        return register(week, printed::add, db.ledger());
    }

    private PayRegisterReport register(int week, PayRegisterPrinter printer, LedgerTransactionRepository ledger) {
        return new PayRegisterService(db.payHistory(), db.employees(), printer,
                new LedgerPostingService(db.accounts(), ledger, JOB_DATE), db.unitOfWork(), JOB_DATE).run(week);
    }

    private static PayRegisterLine line(int number, String name, String gross, String tax, String net) {
        return new PayRegisterLine(number, name, dec(gross), dec(tax), dec(net));
    }

    private static PayRegisterTotals totals(String gross, String tax, String net) {
        return new PayRegisterTotals(dec(gross), dec(tax), dec(net));
    }

    /**
     * L11-L26: order of arrival, not of employee; both rows of employee 1 count; other weeks do not.
     * Gross 400 + 100 + 1100 = 1600.00; tax 20 + 0 + 180 = 200.00; net 380 + 100 + 920 = 1400.00.
     */
    @Test
    public void listsAndTotalsEveryRowOfTheWeekInTableOrder() {
        openAccounts();
        db.add(hourly(1, "10.00"));
        db.add(hourly(3, "10.00"));
        db.add(pay(3, WEEK, "400.00", "20.00", "380.00"));
        db.add(pay(1, WEEK - 1, "7.00", "0.00", "7.00"));
        db.add(pay(1, WEEK, "100.00", "0.00", "100.00"));
        db.add(pay(1, WEEK + 1, "7.00", "0.00", "7.00"));
        db.add(pay(1, WEEK, "1100.00", "180.00", "920.00"));
        register(WEEK);

        assertEquals(List.of(new PayRegisterReport(JOB_DATE, List.of(
                line(3, "EMPLOYEE 3", "400.00", "20.00", "380.00"),
                line(1, "EMPLOYEE 1", "100.00", "0.00", "100.00"),
                line(1, "EMPLOYEE 1", "1100.00", "180.00", "920.00")),
                totals("1600.00", "200.00", "1400.00"))), printed);
        assertEquals(List.of(posting(600000, "1600.00"), posting(230000, "-200.00"), posting(100000, "-1400.00")),
                db.allLedger());
    }

    /** L14-L15: not found gives a blank name, not the previous one, and still counts. Status L does not matter. */
    @Test
    public void unknownEmployeeIsPrintedWithoutAName() {
        db.add(new Employee(1, "ANNA", "HR", dec("10.00"), "L", "H", dec("0.00")));
        db.add(pay(1, WEEK, "10.00", "0.00", "10.00"));
        db.add(pay(2, WEEK, "5.00", "0.00", "5.00"));
        PayRegisterReport report = register(WEEK);

        assertEquals(List.of(line(1, "ANNA", "10.00", "0.00", "10.00"), line(2, "", "5.00", "0.00", "5.00")),
                report.lines());
        assertEquals(totals("15.00", "0.00", "15.00"), report.totals());
    }

    /** PAYRPT, REGHDR: keyword DATE prints the job date. The page break itself is left to the printer. */
    @Test
    public void headingShowsTheJobDate() {
        assertEquals(JOB_DATE, register(WEEK).headingDate());
    }

    /** L10, L27-L30: no rows still gives a report with zero totals; GLPOST then drops the three zero amounts. */
    @Test
    public void aWeekWithoutPayPrintsZeroTotalsAndPostsNothing() {
        openAccounts();
        register(WEEK);

        assertEquals(List.of(new PayRegisterReport(JOB_DATE, List.of(), totals("0.00", "0.00", "0.00"))), printed);
        assertEquals(List.of(), db.allLedger());
    }

    /** L30 comes before L36: at the moment of printing no posting exists. If printing fails, none is made. */
    @Test
    public void printsBeforePosting() {
        openAccounts();
        db.add(pay(1, WEEK, "10.00", "0.00", "10.00"));
        List<Integer> postingsWhenPrinted = new ArrayList<>();
        register(WEEK, report -> postingsWhenPrinted.add(db.allLedger().size()), db.ledger());
        assertEquals(List.of(0), postingsWhenPrinted);
        assertEquals(2, db.allLedger().size());

        assertThrows(InjectedFailure.class, () -> register(WEEK, report -> {
            throw new InjectedFailure();
        }, db.ledger()));
        assertEquals(2, db.allLedger().size());
    }

    /** L37-L39 with a tax total of 0: GLPOST L11 drops it, so two rows remain. */
    @Test
    public void aWeekWithoutTaxHasNoTaxPosting() {
        openAccounts();
        db.add(pay(1, WEEK, "250.00", "0.00", "250.00"));
        register(WEEK);

        assertEquals(List.of(posting(600000, "250.00"), posting(100000, "-250.00")), db.allLedger());
    }

    /** L38, L41 Z-SUB turn the sign round: a negative week credits wages and debits the bank. */
    @Test
    public void negativeTotalsTurnTheSignsRound() {
        openAccounts();
        db.add(pay(1, WEEK, "-50.00", "0.00", "-50.00"));
        register(WEEK);

        assertEquals(List.of(posting(600000, "-50.00"), posting(100000, "50.00")), db.allLedger());
    }

    /** L32-L33: source PAY, reference the week; GLPOST sends the closed bank account to suspense. */
    @Test
    public void postingsCarrySourceAndWeekAlsoInSuspense() {
        db.add(new LedgerAccount(600000, "WAGES", "A"));
        db.add(new LedgerAccount(230000, "TAX PAYABLE", "A"));
        db.add(new LedgerAccount(100000, "BANK", "C"));
        db.add(pay(1, WEEK, "400.00", "20.00", "380.00"));
        register(WEEK);

        assertEquals(List.of(posting(600000, "400.00"), posting(230000, "-20.00"), posting(999999, "-380.00")),
                db.allLedger());
    }

    /** L13, L36-L42: nothing remembers an earlier posting, so the full week is posted again. */
    @Test
    public void runningTheRegisterAgainPostsTheWholeWeekAgain() {
        openAccounts();
        db.add(pay(1, WEEK, "400.00", "20.00", "380.00"));
        register(WEEK);
        db.add(pay(2, WEEK, "100.00", "0.00", "100.00"));
        register(WEEK);

        assertEquals(List.of(posting(600000, "400.00"), posting(230000, "-20.00"), posting(100000, "-380.00"),
                posting(600000, "500.00"), posting(230000, "-20.00"), posting(100000, "-480.00")), db.allLedger());
    }

    /** Totals are 11P 2: 100 * 9999999.99 = 999999999.00, and 0.99 more is exactly the largest total. */
    @Test
    public void largestTotalFits() {
        openAccounts();
        addLargestRows(100);
        db.add(pay(1, WEEK, "0.99", "0.00", "0.99"));

        assertEquals(totals("999999999.99", "0.00", "999999999.99"), register(WEEK).totals());
        assertEquals(List.of(posting(600000, "999999999.99"), posting(100000, "-999999999.99")), db.allLedger());
    }

    /**
     * L21, L23: a fixed-format ADD drops the high digits (rule PAYREG-R04, decision keep).
     * 101 * 9999999.99 = 1009999998.99 -> in 11P 2: 9999998.99.
     */
    @Test
    public void aTotalTooLargeLosesItsHighDigits() {
        openAccounts();
        addLargestRows(101);

        assertEquals(totals("9999998.99", "0.00", "9999998.99"), register(WEEK).totals());
        assertEquals(List.of(posting(600000, "9999998.99"), posting(100000, "-9999998.99")), db.allLedger());
    }

    /**
     * L21-L23: each total loses its own high digits (rule PAYREG-R08, exception). 101 rows:
     * gross 101 * 9999999.99 = 1009999998.99 -> 9999998.99; tax 101 * 4999999.99 = 504999998.99 and
     * net 101 * 5000000.00 = 505000000.00 both fit. The three postings then do not add up to zero.
     */
    @Test
    public void whenOnlyTheGrossTotalIsTooLargeThePostingsDoNotBalance() {
        openAccounts();
        for (int i = 0; i < 101; i++) {
            db.add(pay(1, WEEK, "9999999.99", "4999999.99", "5000000.00"));
        }
        register(WEEK);

        assertEquals(List.of(posting(600000, "9999998.99"), posting(230000, "-504999998.99"),
                posting(100000, "-505000000.00")), db.allLedger());
    }

    private void addLargestRows(int count) {
        for (int i = 0; i < count; i++) {
            db.add(pay(1, WEEK, "9999999.99", "0.00", "9999999.99"));
        }
    }

    /** R11, changed: whichever posting fails, before or after its write, none of the three is saved. */
    @Test
    public void aFailureAtAnyPostingSavesNone() {
        openAccounts();
        db.add(pay(1, WEEK, "400.00", "20.00", "380.00"));
        for (Moment moment : Moment.values()) {
            for (int n = 1; n <= 3; n++) {
                LedgerTransactionRepository failing = InjectedFailure.onPosting(n, moment, db.ledger());
                assertThrows(InjectedFailure.class, () -> register(WEEK, printed::add, failing));
                assertEquals(moment + " " + n, List.of(), db.allLedger());
            }
        }

        register(WEEK);
        assertEquals(List.of(posting(600000, "400.00"), posting(230000, "-20.00"), posting(100000, "-380.00")),
                db.allLedger());
    }

    /** R11: a failure takes back only its own three postings, not those of an earlier run. */
    @Test
    public void aFailureKeepsEarlierPostings() {
        openAccounts();
        db.add(pay(1, WEEK, "400.00", "20.00", "380.00"));
        register(WEEK);
        assertThrows(InjectedFailure.class,
                () -> register(WEEK, printed::add, InjectedFailure.onPosting(3, Moment.AFTER_THE_WRITE, db.ledger())));

        assertEquals(List.of(posting(600000, "400.00"), posting(230000, "-20.00"), posting(100000, "-380.00")),
                db.allLedger());
    }
}
