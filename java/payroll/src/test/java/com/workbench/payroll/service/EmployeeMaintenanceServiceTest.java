package com.workbench.payroll.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.workbench.payroll.model.AuditRecord;
import com.workbench.payroll.model.Employee;
import com.workbench.payroll.support.EveryStore;
import com.workbench.payroll.support.InjectedFailure;
import com.workbench.payroll.support.ScriptedScreens;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.Test;

/** Expected values worked out from EMPMNT.rpgle, EMPMNTD.dspf, EMPMAST.pf and AUDLOGR.rpgle. */
public class EmployeeMaintenanceServiceTest extends EveryStore {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);

    private AuditLogger audit() {
        return new AuditLogService(db.auditLog(), CLOCK, "PAYCLERK");
    }

    private EmployeeMaintenanceService service() {
        return new EmployeeMaintenanceService(db.employees(), audit(), db.unitOfWork());
    }

    private EmployeeMaintenanceResult save(int number, String department, String rate, String status) {
        return service().maintain(number, shown -> EmployeeChange.save(department, dec(rate), status));
    }

    private static Employee anna(String department, String rate, String status) {
        return new Employee(1, "ANNA", department, dec(rate), status, "H", dec("123.45"));
    }

    private static AuditRecord rateChangeOf(int number) {
        return new AuditRecord(number, dec("0.00"), dec("0.00"), TODAY, "PAYRATE", "PAYCLERK");
    }

    // --- EMPMNT-R01, R02, R03, R05: the conversation

    /** L20-L24, L57: after an update the prompt returns with the message; F3 there ends the program. */
    @Test
    public void asksForEmployeesUntilF3() {
        db.add(anna("HR", "10.00", "A"));
        db.add(hourly(2, "20.00"));
        ScriptedScreens user = new ScriptedScreens()
                .employee(1).answer(EmployeeChange.save("IT", dec("11.00"), "A"))
                .employee(7)
                .employee(2).answer(EmployeeChange.save("HR", dec("24.01"), "A"))
                .employee(2).answer(EmployeeChange.cancel())
                .f3();
        service().run(user);

        // L36 clears the message before the change screen, so after F12 (L38-L40) the prompt shows none.
        assertEquals(List.of("", "Employee updated", "Employee not found", "Raise is above 20 percent", ""),
                user.messages);
        assertTrue(user.finished());
        assertEquals(List.of(anna("IT", "11.00", "A"), hourly(2, "20.00")), db.allEmployees());
        assertEquals(List.of(rateChangeOf(1)), db.allAuditLog());
    }

    /** L22-L23: F3 at once. */
    @Test
    public void f3OnTheFirstScreenDoesNothing() {
        ScriptedScreens user = new ScriptedScreens().f3();
        service().run(user);

        assertEquals(List.of(""), user.messages);
        assertEquals(List.of(), user.shown);
    }

    /** L26-L29: refused, the change screen is not shown and no employee is added. */
    @Test
    public void unknownEmployeeIsRefused() {
        db.add(anna("HR", "10.00", "A"));
        EmployeeMaintenanceResult result = service().maintain(2, shown -> {
            fail("the change screen must not open");
            return null;
        });

        assertEquals("Employee not found", result.message());
        assertEquals(List.of(anna("HR", "10.00", "A")), db.allEmployees());
    }

    /** SEMPN is 7Y 0. */
    @Test
    public void employeeNumberHasSevenDigits() {
        db.add(hourly(9999999, "10.00"));
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(9999999, "HR", "10.00", "A"));
        assertThrows(RuntimeException.class, () -> new EmployeeSelection(ScreenKey.ENTER, 10000000));
    }

    /**
     * L22, L26: cancelKey is not tested on the prompt, and CA12 sends no typed data. The first F12 looks up 0, a
     * later one the number that was entered last, not the 2 typed before F12.
     */
    @Test
    public void f12OnTheFirstScreenLooksUpThePreviousNumber() {
        db.add(anna("HR", "10.00", "A"));
        db.add(hourly(2, "20.00"));
        ScriptedScreens user = new ScriptedScreens()
                .f12(1)
                .employee(1).answer(EmployeeChange.cancel())
                .f12(2).answer(EmployeeChange.save("IT", dec("10.00"), "A"))
                .employee(7)
                .f12(1)
                .f3();
        service().run(user);

        assertEquals(List.of("", "Employee not found", "", "Employee updated", "Employee not found",
                "Employee not found"), user.messages);
        assertEquals(List.of(1, 1), user.shown.stream().map(EmployeeDetails::number).toList());
        assertEquals("IT", db.allEmployees().get(0).department());
    }

    /** L38-L40: F3 discards the change and the loop test then ends the program. The script holds nothing more. */
    @Test
    public void f3OnTheChangeScreenDiscardsAndEnds() {
        db.add(anna("HR", "10.00", "A"));
        ScriptedScreens user = new ScriptedScreens().employee(1)
                .answer(new EmployeeChange(ScreenKey.EXIT, "IT", dec("11.00"), "L"));
        service().run(user);

        assertEquals(List.of(""), user.messages);
        assertEquals(List.of(anna("HR", "10.00", "A")), db.allEmployees());
        assertEquals(List.of(), db.allAuditLog());
    }

    /** L38-L40: F12 with changed values on the screen saves nothing and goes back to the prompt. */
    @Test
    public void f12OnTheChangeScreenDiscardsAndAsksAgain() {
        db.add(anna("HR", "10.00", "A"));
        ScriptedScreens user = new ScriptedScreens().employee(1)
                .answer(new EmployeeChange(ScreenKey.CANCEL, "IT", dec("11.00"), "L")).f3();
        service().run(user);

        assertEquals(List.of("", ""), user.messages);
        assertEquals(List.of(anna("HR", "10.00", "A")), db.allEmployees());
        assertEquals(List.of(), db.allAuditLog());
    }

    // --- EMPMNT-R04

    /** L32-L37: the screen gets the current values, also for an employee who is not active. */
    @Test
    public void showsTheCurrentValuesWhateverTheStatus() {
        db.add(anna("HR", "10.50", "L"));
        ScriptedScreens user = new ScriptedScreens().employee(1).answer(EmployeeChange.cancel()).f3();
        service().run(user);

        assertEquals(List.of(new EmployeeDetails(1, "ANNA", "HR", dec("10.50"), "L")), user.shown);
    }

    // --- EMPMNT-R06

    /** L44: 10.00 * 1.20 = 12.00. Exactly that is allowed, one cent more is not. */
    @Test
    public void twentyPercentIsAllowedAndOneCentMoreIsNot() {
        db.add(anna("HR", "10.00", "A"));
        assertEquals("Raise is above 20 percent", save(1, "IT", "12.01", "L").message());
        // Department and status are lost with it (L45-L47).
        assertEquals(List.of(anna("HR", "10.00", "A")), db.allEmployees());
        assertEquals(List.of(), db.allAuditLog());

        assertEquals("Employee updated", save(1, "IT", "12.00", "L").message());
        assertEquals(List.of(anna("IT", "12.00", "L")), db.allEmployees());
    }

    /** L44 compares without rounding: 10.04 * 1.20 = 12.048. 12.04 passes; 12.05 does not, although 12.048 rounds to it. */
    @Test
    public void theLimitIsNotRounded() {
        db.add(anna("HR", "10.04", "A"));
        assertEquals(EmployeeMaintenanceResult.RAISE_TOO_HIGH, save(1, "HR", "12.05", "A"));
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(1, "HR", "12.04", "A"));
    }

    /** The limit is per change: 10.00 -> 12.00 -> 14.40 (12.00 * 1.20). */
    @Test
    public void twoRaisesInARowAreBothAllowed() {
        db.add(anna("HR", "10.00", "A"));
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(1, "HR", "12.00", "A"));
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(1, "HR", "14.40", "A"));
        assertEquals(List.of(rateChangeOf(1), rateChangeOf(1)), db.allAuditLog());
    }

    /** 0 * 1.20 = 0, so 0.01 is above the limit; other changes can be saved while the rate stays 0. */
    @Test
    public void aRateOfZeroCannotBeRaised() {
        db.add(anna("HR", "0.00", "A"));
        assertEquals(EmployeeMaintenanceResult.RAISE_TOO_HIGH, save(1, "HR", "0.01", "A"));
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(1, "IT", "0.00", "A"));
        assertEquals(List.of(anna("IT", "0.00", "A")), db.allEmployees());
    }

    /** -20.00 * 1.20 = -24.00. The unchanged -20.00 and -23.99 are above that; -24.00 is not. */
    @Test
    public void aNegativeRateCanOnlyGoDown() {
        db.add(anna("HR", "-20.00", "A"));
        assertEquals(EmployeeMaintenanceResult.RAISE_TOO_HIGH, save(1, "IT", "-20.00", "A"));
        assertEquals(EmployeeMaintenanceResult.RAISE_TOO_HIGH, save(1, "IT", "-23.99", "A"));
        assertEquals(List.of(anna("HR", "-20.00", "A")), db.allEmployees());
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(1, "IT", "-24.00", "A"));
    }

    // --- EMPMNT-R07, R08

    /** L50-L53 change three fields only: name, type and salary stay. The entries are not checked: status ?, rate below 0. */
    @Test
    public void savesTheThreeFieldsAsEnteredAndNothingElse() {
        db.add(anna("HR", "10.00", "A"));
        assertEquals("Employee updated", save(1, "?", "-0.01", "?").message());
        assertEquals(List.of(anna("?", "-0.01", "?")), db.allEmployees());

        db.add(hourly(2, "10.00"));
        assertEquals("Employee updated", save(2, "", "0.00", "").message());
        assertEquals(new Employee(2, "EMPLOYEE 2", "", dec("0.00"), "", "H", dec("0.00")), db.allEmployees().get(1));
    }

    /**
     * EMPMNTD.dspf: SDEPT and SESTS have no CHECK(LC), so the screen hands small letters over as capitals. Employee 1
     * was L and gets "a", which arrives as A: PAYCALC L17 then pays 2 * 11.00 = 22.00, no tax below 300.
     * Employee 2 gets "l", which arrives as L: not paid, card E.
     */
    @Test
    public void typedSmallLettersAreSavedAsCapitalsAndTheEmployeeIsPaid() {
        db.add(anna("HR", "10.00", "L"));
        db.add(hourly(2, "10.00"));
        db.add(card(1, WEEK, "2.00", "0.00", "A"));
        db.add(card(2, WEEK, "2.00", "0.00", "A"));
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(1, "i2t", "11.00", "a"));
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(2, "hr", "10.00", "l"));
        assertEquals(anna("I2T", "11.00", "A"), db.allEmployees().get(0));
        assertEquals(new Employee(2, "EMPLOYEE 2", "HR", dec("10.00"), "L", "H", dec("0.00")),
                db.allEmployees().get(1));

        new PayCalculationService(db.timeCards(), db.employees(), db.payHistory(), db.unitOfWork()).run(WEEK);
        assertEquals(List.of(pay(1, WEEK, "22.00", "0.00", "22.00")), db.allPayHistory());
        assertEquals(List.of(card(1, WEEK, "2.00", "0.00", "P"), card(2, WEEK, "2.00", "0.00", "E")),
                db.allTimeCards());
    }

    /** A one-character field cannot take a capital of two letters (sharp s would become SS): the letter stays. */
    @Test
    public void aLetterWithoutAOneCharacterCapitalStays() {
        db.add(anna("HR", "10.00", "A"));
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(1, "a\u00dfb", "10.00", "\u00df"));
        assertEquals(List.of(anna("A\u00dfB", "10.00", "\u00df")), db.allEmployees());
    }

    /** Only typing makes capitals: small letters already in the table, left as shown (L32, L34), are saved unchanged. */
    @Test
    public void smallLettersAlreadyInTheTableStayWhenNotTyped() {
        db.add(anna("hr", "10.00", "a"));
        ScriptedScreens user = new ScriptedScreens().employee(1)
                .answer(EmployeeChange.save("hr", dec("11.00"), "a")).f3();
        service().run(user);

        assertEquals(List.of(new EmployeeDetails(1, "ANNA", "hr", dec("10.00"), "a")), user.shown);
        assertEquals(List.of(anna("hr", "11.00", "a")), db.allEmployees());
    }

    /** SDEPT 3A, SRATE 7Y 2, SESTS 1A: the largest values are saved, larger ones cannot be entered. */
    @Test
    public void enteredValuesHaveTheSizeOfTheScreenFields() {
        db.add(anna("HR", "99999.99", "A"));
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(1, "ABC", "99999.99", "Z"));
        assertEquals(List.of(anna("ABC", "99999.99", "Z")), db.allEmployees());
        assertThrows(RuntimeException.class, () -> EmployeeChange.save("ABCD", dec("1.00"), "A"));
        assertThrows(RuntimeException.class, () -> EmployeeChange.save("HR", dec("100000.00"), "A"));
        assertThrows(RuntimeException.class, () -> EmployeeChange.save("HR", dec("1.001"), "A"));
        assertThrows(RuntimeException.class, () -> EmployeeChange.save("HR", dec("1.00"), "AL"));
    }

    /** L54-L55: up or down by one cent is logged. */
    @Test
    public void everyRateChangeIsLogged() {
        db.add(anna("HR", "10.00", "A"));
        save(1, "HR", "10.01", "A");
        save(1, "HR", "10.00", "A");

        assertEquals(List.of(rateChangeOf(1), rateChangeOf(1)), db.allAuditLog());
    }

    /** L54: department and status changes, or no change at all, leave no audit record. 10 equals 10.00. */
    @Test
    public void withoutARateChangeNothingIsLogged() {
        db.add(anna("HR", "10.00", "A"));
        assertEquals("Employee updated", save(1, "IT", "10.00", "L").message());
        assertEquals("Employee updated", save(1, "IT", "10", "L").message());

        assertEquals(List.of(anna("IT", "10.00", "L")), db.allEmployees());
        assertEquals(List.of(), db.allAuditLog());
    }

    // --- EMPMNT-R09, changed: employee and audit record together

    /** The employee is updated, then the audit program fails: the new rate must be gone too. */
    @Test
    public void failureBeforeTheAuditRecordSavesNeither() {
        assertNothingSaved((key, action) -> {
            throw new InjectedFailure();
        });
    }

    /** Both are written, but the work fails before it is saved. */
    @Test
    public void failureAfterTheAuditRecordSavesNeither() {
        assertNothingSaved((key, action) -> {
            audit().log(key, action);
            throw new InjectedFailure();
        });
    }

    private void assertNothingSaved(AuditLogger failing) {
        db.add(anna("HR", "10.00", "A"));
        ScriptedScreens user = new ScriptedScreens().employee(1)
                .answer(EmployeeChange.save("IT", dec("11.00"), "L")).f3();
        EmployeeMaintenanceService service =
                new EmployeeMaintenanceService(db.employees(), failing, db.unitOfWork());
        assertThrows(InjectedFailure.class, () -> service.run(user));

        assertEquals(List.of(""), user.messages); // never "Employee updated"
        assertEquals(List.of(anna("HR", "10.00", "A")), db.allEmployees());
        assertEquals(List.of(), db.allAuditLog());

        // The same change works afterwards.
        assertEquals(EmployeeMaintenanceResult.UPDATED, save(1, "IT", "11.00", "L"));
        assertEquals(List.of(anna("IT", "11.00", "L")), db.allEmployees());
        assertEquals(List.of(rateChangeOf(1)), db.allAuditLog());
    }
}
