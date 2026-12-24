package com.workbench.payroll.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.repository.TimeCardRepository;
import com.workbench.payroll.support.EveryStore;
import com.workbench.payroll.support.InjectedFailure;
import com.workbench.payroll.support.InjectedFailure.Moment;
import java.util.List;
import org.junit.Test;

/** Expected values worked out by hand from PAYCALC.rpgle, EMPMAST.pf, TIMECARD.pf and PAYHIST.pf. */
public class PayCalculationServiceTest extends EveryStore {
    private void calculate(int week) {
        calculate(week, db.timeCards());
    }

    private void calculate(int week, TimeCardRepository timeCards) {
        new PayCalculationService(timeCards, db.employees(), db.payHistory(), db.unitOfWork()).run(week);
    }

    /** Pays one card and checks the whole PAYHIST row and the new card status. */
    private void assertPay(Employee employee, String hours, String overtime, String gross, String tax, String net) {
        db.add(employee);
        db.add(card(employee.number(), WEEK, hours, overtime, "A"));
        int before = db.allPayHistory().size();
        calculate(WEEK);
        assertEquals(before + 1, db.allPayHistory().size());
        assertEquals(pay(employee.number(), WEEK, gross, tax, net), db.allPayHistory().get(before));
    }

    /** Hourly, 1 hour: gross is the rate itself, which puts the gross exactly where the tax test needs it. */
    private void assertTax(int number, String gross, String tax, String net) {
        assertPay(hourly(number, gross), "1.00", "0.00", gross, tax, net);
    }

    // --- PAYCALC-R01

    /** L13-L14: week and status A must both match; N, P, E and the weeks on either side stay as they are. */
    @Test
    public void onlyApprovedCardsOfTheWeekArePaid() {
        for (int i = 1; i <= 4; i++) {
            db.add(hourly(i, "10.00"));
        }
        db.add(card(1, WEEK - 1, "1.00", "0.00", "A"));
        db.add(card(1, WEEK, "1.00", "0.00", "N"));
        db.add(card(2, WEEK, "1.00", "0.00", "P"));
        db.add(card(3, WEEK, "1.00", "0.00", "E"));
        db.add(card(4, WEEK, "1.00", "0.00", "A"));
        db.add(card(1, WEEK + 1, "1.00", "0.00", "A"));
        calculate(WEEK);

        assertEquals(List.of(pay(4, WEEK, "10.00", "0.00", "10.00")), db.allPayHistory());
        assertEquals(List.of(card(1, WEEK - 1, "1.00", "0.00", "A"), card(1, WEEK, "1.00", "0.00", "N"),
                card(2, WEEK, "1.00", "0.00", "P"), card(3, WEEK, "1.00", "0.00", "E"),
                card(4, WEEK, "1.00", "0.00", "P"), card(1, WEEK + 1, "1.00", "0.00", "A")), db.allTimeCards());
    }

    /** L10-L11, L26 read TIMECARD by its key TCWEEK, TCEMPN: numeric order, whatever the order of arrival. */
    @Test
    public void cardsArePaidInKeyOrder() {
        for (int number : new int[] {1000000, 20, 9}) {
            db.add(hourly(number, "1.00"));
            db.add(card(number, WEEK, "1.00", "0.00", "A"));
        }
        calculate(WEEK);

        assertEquals(List.of(pay(9, WEEK, "1.00", "0.00", "1.00"), pay(20, WEEK, "1.00", "0.00", "1.00"),
                pay(1000000, WEEK, "1.00", "0.00", "1.00")), db.allPayHistory());
    }

    /** L12: end of file at once, or no matching card, ends normally. */
    @Test
    public void noCardsOrNoMatchingCardsEndsNormally() {
        calculate(WEEK);
        db.add(hourly(1, "10.00"));
        db.add(card(1, WEEK, "1.00", "0.00", "A"));
        calculate(WEEK + 1);

        assertEquals(List.of(), db.allPayHistory());
        assertEquals(List.of(card(1, WEEK, "1.00", "0.00", "A")), db.allTimeCards());
    }

    /** L9: PWEEK is 6 0. 999999 fits; MAINMNU (week = MNUM) stops with an error on 7 digits before any pay. */
    @Test
    public void weekHasSixDigits() {
        db.add(hourly(1, "10.00"));
        db.add(card(1, 999999, "1.00", "0.00", "A"));
        assertThrows(RuntimeException.class, () -> calculate(1000000));
        assertEquals(List.of(), db.allPayHistory());
        calculate(999999);
        assertEquals(List.of(pay(1, 999999, "10.00", "0.00", "10.00")), db.allPayHistory());
    }

    // --- PAYCALC-R02, R03

    /** L15-L20 read EMPMAST at the time of the run: the new rate counts, not the one when the card was made. */
    @Test
    public void rateIsTheOneAtTheTimeOfTheRun() {
        db.add(hourly(1, "10.00"));
        db.add(card(1, WEEK, "10.00", "0.00", "A"));
        db.employees().update(hourly(1, "11.00"));
        calculate(WEEK);

        assertEquals(List.of(pay(1, WEEK, "110.00", "0.00", "110.00")), db.allPayHistory());
    }

    /** L16-L17, L21-L24: not found, status L and blank status. The active employee after them is still paid. */
    @Test
    public void unknownAndInactiveEmployeesGetAnErrorCardAndNoPay() {
        db.add(new Employee(2, "ON L", "HR", dec("10.00"), "L", "H", dec("0.00")));
        db.add(new Employee(3, "BLANK", "HR", dec("10.00"), "", "S", dec("5200.00")));
        db.add(hourly(4, "10.00"));
        for (int i = 1; i <= 4; i++) {
            db.add(card(i, WEEK, "2.00", "0.00", "A"));
        }
        calculate(WEEK);

        assertEquals(List.of(card(1, WEEK, "2.00", "0.00", "E"), card(2, WEEK, "2.00", "0.00", "E"),
                card(3, WEEK, "2.00", "0.00", "E"), card(4, WEEK, "2.00", "0.00", "P")), db.allTimeCards());
        assertEquals(List.of(pay(4, WEEK, "20.00", "0.00", "20.00")), db.allPayHistory());
    }

    /** CHAIN that finds nothing keeps the old record in RPG; employee 1's rate must not be used for employee 2. */
    @Test
    public void unknownEmployeeAfterAKnownOneIsNotPaidWithOldValues() {
        db.add(hourly(1, "10.00"));
        db.add(card(1, WEEK, "1.00", "0.00", "A"));
        db.add(card(2, WEEK, "1.00", "0.00", "A"));
        calculate(WEEK);

        assertEquals(List.of(pay(1, WEEK, "10.00", "0.00", "10.00")), db.allPayHistory());
    }

    // --- PAYCALC-R04

    /** L33 DIV(H). 52.26 / 52 = 1.005 gives 1.01 (cut off: 1.00). 52.25 / 52 = 1.0048.. gives 1.00. */
    @Test
    public void salaryDividedBy52IsRoundedHalfUp() {
        assertPay(salaried(1, "52.26"), "40.00", "10.00", "1.01", "0.00", "1.01");
        assertPay(salaried(2, "52.25"), "40.00", "10.00", "1.00", "0.00", "1.00");
        // Half away from zero: -52.26 / 52 = -1.005 gives -1.01.
        assertPay(salaried(3, "-52.26"), "40.00", "10.00", "-1.01", "0.00", "-1.01");
    }

    /** L32-L33 do not look at the hours. 52000.00 / 52 = 1000.00, tax (1000 - 300) * 0.20 = 140.00. */
    @Test
    public void salariedPayIgnoresHours() {
        assertPay(salaried(1, "52000.00"), "0.00", "0.00", "1000.00", "140.00", "860.00");
        assertPay(salaried(2, "52000.00"), "80.00", "20.00", "1000.00", "140.00", "860.00");
    }

    /** EMSAL 9P 2. 9999999.99 / 52 = 192307.6921 -> 192307.69; tax 140 + 191307.69 * 0.40 = 76663.076 -> 76663.08. */
    @Test
    public void largestSalary() {
        assertPay(salaried(1, "9999999.99"), "0.00", "0.00", "192307.69", "76663.08", "115644.61");
    }

    // --- PAYCALC-R05

    /** L35 MULT(H). 0.50 * 1.01 = 0.505 -> 0.51 (cut off: 0.50); -0.505 -> -0.51; 0.50 * 0.99 = 0.495 -> 0.50. */
    @Test
    public void normalPayIsRoundedHalfUp() {
        assertPay(hourly(1, "1.01"), "0.50", "0.00", "0.51", "0.00", "0.51");
        assertPay(hourly(2, "1.01"), "-0.50", "0.00", "-0.51", "0.00", "-0.51");
        assertPay(hourly(3, "0.99"), "0.50", "0.00", "0.50", "0.00", "0.50");
        // 0.33 * 1.01 = 0.3333 -> 0.33
        assertPay(hourly(4, "1.01"), "0.33", "0.00", "0.33", "0.00", "0.33");
    }

    /** L32, L34: every type but S is hourly. Blank and X get 2 * 10.00, not 5200 / 52 = 100.00. */
    @Test
    public void everyTypeButSIsHourly() {
        assertPay(new Employee(1, "A", "HR", dec("10.00"), "A", "", dec("5200.00")),
                "2.00", "0.00", "20.00", "0.00", "20.00");
        assertPay(new Employee(2, "B", "HR", dec("10.00"), "A", "X", dec("5200.00")),
                "2.00", "0.00", "20.00", "0.00", "20.00");
    }

    /**
     * GROSS is 9P 2. 100.00 * 99999.99 = 9999999.00 still fits; tax 140 + 9998999.00 * 0.40 = 3999739.60;
     * net 9999999.00 - 3999739.60 = 6000259.40.
     */
    @Test
    public void grossJustBelowTheFieldLimit() {
        assertPay(hourly(1, "99999.99"), "100.00", "0.00", "9999999.00", "3999739.60",
                "6000259.40");
    }

    /**
     * L35: a fixed-format MULT drops the high digits (rule R05, decision keep).
     * 999.99 * 99999.99 = 99998990.0001 -> 99998990.00 -> in 9P 2: 9998990.00.
     * Tax 140 + (9998990.00 - 1000) * 0.40 = 140 + 3999196.00 = 3999336.00; net 5999654.00.
     */
    @Test
    public void normalPayTooLargeForGrossLosesItsHighDigits() {
        assertPay(hourly(1, "99999.99"), "999.99", "0.00", "9998990.00", "3999336.00", "5999654.00");
    }

    // --- PAYCALC-R06

    /** L36 rounds once: 8 * 10.01 * 1.5 = 120.12. Rounding the overtime rate first (15.02) would give 120.16. */
    @Test
    public void overtimeIsRoundedOnceAtTheEnd() {
        assertPay(hourly(1, "10.01"), "0.00", "8.00", "120.12", "0.00", "120.12");
        // 1.00 * 0.01 * 1.5 = 0.015 -> 0.02 (cut off: 0.01); negative: -0.02
        assertPay(hourly(2, "0.01"), "0.00", "1.00", "0.02", "0.00", "0.02");
        assertPay(hourly(3, "0.01"), "0.00", "-1.00", "-0.02", "0.00", "-0.02");
    }

    /** L35-L37: 0.505 -> 0.51 and 0.7575 -> 0.76, sum 1.27. One rounding at the end would give 1.2625 -> 1.26. */
    @Test
    public void normalPayAndOvertimeAreRoundedSeparately() {
        assertPay(hourly(1, "1.01"), "0.50", "0.50", "1.27", "0.00", "1.27");
    }

    /** Overtime is never derived from the hours: 60 normal hours at 10.00 are 600.00, tax 300 * 0.20 = 60.00. */
    @Test
    public void sixtyNormalHoursAreNotOvertime() {
        assertPay(hourly(1, "10.00"), "60.00", "0.00", "600.00", "60.00", "540.00");
    }

    /**
     * L37: a fixed-format ADD drops the high digits (rule R06, decision keep).
     * 100 * 50000 = 5000000.00; 80 * 50000 * 1.5 = 6000000.00; sum 11000000.00 -> in 9P 2: 1000000.00.
     * Tax 140 + 999000 * 0.40 = 399740.00; net 600260.00.
     */
    @Test
    public void sumTooLargeForGrossLosesItsHighDigits() {
        assertPay(hourly(1, "50000.00"), "100.00", "80.00", "1000000.00", "399740.00", "600260.00");
    }

    /** L36 is an EVAL: 200 * 50000 * 1.5 = 15000000.00 does not fit OtPay 9P 2 and stops the run (RNX0103). */
    @Test
    public void overtimeTooLargeStopsTheRunAndSavesNothingForThatCard() {
        db.add(hourly(1, "10.00"));
        db.add(hourly(2, "50000.00"));
        db.add(hourly(3, "10.00"));
        db.add(card(1, WEEK, "1.00", "0.00", "A"));
        db.add(card(2, WEEK, "1.00", "200.00", "A"));
        db.add(card(3, WEEK, "1.00", "0.00", "A"));
        assertThrows(RuntimeException.class, () -> calculate(WEEK));

        assertEquals(List.of(pay(1, WEEK, "10.00", "0.00", "10.00")), db.allPayHistory());
        assertEquals(List.of(card(1, WEEK, "1.00", "0.00", "P"), card(2, WEEK, "1.00", "200.00", "A"),
                card(3, WEEK, "1.00", "0.00", "A")), db.allTimeCards());
    }

    // --- PAYCALC-R07, R08, R09, R10

    /** L43-L44: up to and including 300. */
    @Test
    public void noTaxUpToAndIncluding300() {
        assertTax(1, "299.99", "0.00", "299.99");
        assertTax(2, "300.00", "0.00", "300.00");
        assertTax(3, "0.00", "0.00", "0.00");
        assertTax(4, "-400.00", "0.00", "-400.00");
    }

    /** L45-L46: (gross - 300) * 0.20, half up. 0.03 * 0.20 = 0.006 -> 0.01, where cutting off gives 0.00. */
    @Test
    public void twentyPercentAbove300UpToAndIncluding1000() {
        assertTax(1, "300.01", "0.00", "300.01"); // 0.002
        assertTax(2, "300.02", "0.00", "300.02"); // 0.004
        assertTax(3, "300.03", "0.01", "300.02"); // 0.006
        assertTax(4, "650.00", "70.00", "580.00"); // 350 * 0.20
        assertTax(5, "999.99", "140.00", "859.99"); // 699.99 * 0.20 = 139.998
        assertTax(6, "1000.00", "140.00", "860.00"); // 700 * 0.20
    }

    /** L47-L48: 140 + (gross - 1000) * 0.40, half up. */
    @Test
    public void fortyPercentAbove1000() {
        assertTax(1, "1000.01", "140.00", "860.01"); // 140.004
        assertTax(2, "1000.02", "140.01", "860.01"); // 140.008; cut off: 140.00
        assertTax(3, "1002.50", "141.00", "861.50"); // 140 + 1.00
        assertTax(4, "2000.00", "540.00", "1460.00"); // 140 + 400
    }

    // --- PAYCALC-R11, R12

    /** L52-L57: a row is written for zero pay, and an earlier row for the same employee and week does not matter. */
    @Test
    public void zeroPayAndAnEarlierRowStillGiveANewRow() {
        db.add(pay(1, WEEK, "5.00", "0.00", "5.00"));
        db.add(hourly(1, "10.00"));
        db.add(card(1, WEEK, "0.00", "0.00", "A"));
        calculate(WEEK);

        assertEquals(List.of(pay(1, WEEK, "5.00", "0.00", "5.00"), pay(1, WEEK, "0.00", "0.00", "0.00")),
                db.allPayHistory());
    }

    /** L14, L58, L24: the second run finds P and E cards only; a card approved later is the only one it pays. */
    @Test
    public void aSecondRunPaysOnlyCardsApprovedSince() {
        db.add(hourly(1, "10.00"));
        db.add(hourly(2, "20.00"));
        db.add(card(1, WEEK, "1.00", "0.00", "A"));
        db.add(card(3, WEEK, "1.00", "0.00", "A"));
        calculate(WEEK);
        db.add(card(2, WEEK, "1.00", "0.00", "A"));
        calculate(WEEK);
        calculate(WEEK);

        assertEquals(List.of(pay(1, WEEK, "10.00", "0.00", "10.00"), pay(2, WEEK, "20.00", "0.00", "20.00")),
                db.allPayHistory());
        assertEquals(List.of("P", "P", "E"), db.allTimeCards().stream().map(TimeCard::status).toList());
    }

    // --- PAYCALC-R13, changed: one transaction per card

    /** The pay record is written, then the card update fails. That pay record must be gone, card 1 stays saved. */
    @Test
    public void failureBetweenPayRecordAndCardSavesNeither() {
        stopAtCardTwo(Moment.BEFORE_THE_WRITE);
    }

    /** Both writes are done, but the work fails before it is saved. */
    @Test
    public void failureAfterBothWritesSavesNeither() {
        stopAtCardTwo(Moment.AFTER_THE_WRITE);
    }

    private void stopAtCardTwo(Moment moment) {
        for (int i = 1; i <= 3; i++) {
            db.add(hourly(i, "10.00"));
            db.add(card(i, WEEK, "1.00", "0.00", "A"));
        }
        assertThrows(InjectedFailure.class,
                () -> calculate(WEEK, InjectedFailure.onCardOf(2, moment, db.timeCards())));
        assertEquals(List.of(pay(1, WEEK, "10.00", "0.00", "10.00")), db.allPayHistory());
        assertEquals(List.of("P", "A", "A"), db.allTimeCards().stream().map(TimeCard::status).toList());

        // The next run pays the other two, and nobody twice.
        calculate(WEEK);
        assertEquals(List.of(pay(1, WEEK, "10.00", "0.00", "10.00"), pay(2, WEEK, "10.00", "0.00", "10.00"),
                pay(3, WEEK, "10.00", "0.00", "10.00")), db.allPayHistory());
        assertEquals(List.of("P", "P", "P"), db.allTimeCards().stream().map(TimeCard::status).toList());
    }
}
