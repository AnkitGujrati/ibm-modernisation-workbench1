package com.workbench.payroll.service;

import static org.junit.Assert.assertEquals;

import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.model.LedgerTransaction;
import com.workbench.payroll.support.EveryStore;
import java.time.LocalDate;
import java.util.List;
import org.junit.Test;

/** Expected values worked out from GLPOST.rpgle, GLACCT.pf and GLTRAN.pf. */
public class LedgerPostingServiceTest extends EveryStore {
    private LedgerPostingService service() {
        return new LedgerPostingService(db.accounts(), db.ledger(), JOB_DATE);
    }

    /** L11-L12: zero goes straight to ENDPGM, also for an account that does not exist. */
    @Test
    public void zeroIsNotPosted() {
        openAccounts();
        service().post(600000, dec("0.00"), "PAY", WEEK);
        service().post(123456, dec("0"), "PAY", WEEK);

        assertEquals(List.of(), db.allLedger());
    }

    /** One cent on each side of zero is posted, with its sign (L23). */
    @Test
    public void oneCentEachSideOfZeroIsPosted() {
        openAccounts();
        service().post(600000, dec("0.01"), "PAY", WEEK);
        service().post(600000, dec("-0.01"), "PAY", WEEK);

        assertEquals(List.of(posting(600000, "0.01"), posting(600000, "-0.01")), db.allLedger());
    }

    /** L16-L20: found and status A. */
    @Test
    public void openAccountGetsTheAmount() {
        openAccounts();
        service().post(230000, dec("-355.00"), "PAY", WEEK);

        assertEquals(List.of(posting(230000, "-355.00")), db.allLedger());
    }

    /** L16-L18: not found; closed (C); blank status. All go to 999999 with the amount unchanged. */
    @Test
    public void unknownClosedAndBlankStatusGoToSuspense() {
        db.add(new LedgerAccount(100000, "BANK", "C"));
        db.add(new LedgerAccount(230000, "TAX PAYABLE", ""));
        service().post(600000, dec("10.00"), "PAY", WEEK);
        service().post(100000, dec("-4.00"), "PAY", WEEK);
        service().post(230000, dec("-6.00"), "PAY", WEEK);

        assertEquals(List.of(posting(999999, "10.00"), posting(999999, "-4.00"), posting(999999, "-6.00")),
                db.allLedger());
    }

    /** L18 sets 999999 without a lookup, so a closed suspense account does not matter. */
    @Test
    public void suspenseAccountItselfIsNotChecked() {
        db.add(new LedgerAccount(999999, "SUSPENSE", "C"));
        service().post(600000, dec("10.00"), "PAY", WEEK);

        assertEquals(List.of(posting(999999, "10.00")), db.allLedger());
    }

    /** L23-L25 and the field sizes: PAMT 11 2, PSRC 3, PREF 7 0. The largest values arrive unchanged. */
    @Test
    public void largestAmountSourceAndReferenceArriveUnchanged() {
        openAccounts();
        service().post(600000, dec("999999999.99"), "ABC", 9999999);
        service().post(600000, dec("-999999999.99"), "X", 0);

        assertEquals(List.of(new LedgerTransaction(600000, JOB_DATE, dec("999999999.99"), "ABC", 9999999),
                new LedgerTransaction(600000, JOB_DATE, dec("-999999999.99"), "X", 0)), db.allLedger());
    }

    /** No check for an earlier posting: the same call twice gives two rows. */
    @Test
    public void theSamePostingTwiceGivesTwoRows() {
        openAccounts();
        service().post(600000, dec("5.00"), "PAY", WEEK);
        service().post(600000, dec("5.00"), "PAY", WEEK);

        assertEquals(List.of(posting(600000, "5.00"), posting(600000, "5.00")), db.allLedger());
    }

    /** L22: *DATE is the job date, whatever today is. Year end and leap day as yyyymmdd survive the round trip. */
    @Test
    public void postsOnTheJobDate() {
        openAccounts();
        for (LocalDate date : List.of(LocalDate.of(2026, 12, 31), LocalDate.of(2028, 2, 29),
                LocalDate.of(2027, 1, 1))) {
            new LedgerPostingService(db.accounts(), db.ledger(), date).post(600000, dec("1.00"), "PAY", WEEK);
        }

        assertEquals(List.of(LocalDate.of(2026, 12, 31), LocalDate.of(2028, 2, 29), LocalDate.of(2027, 1, 1)),
                db.allLedger().stream().map(LedgerTransaction::postingDate).toList());
    }

    /** L14, L28: loaded between calls. After an open account the old GASTAT is still 'A', but *IN90 decides. */
    @Test
    public void anUnknownAccountAfterAnOpenOneStillGoesToSuspense() {
        openAccounts();
        LedgerPostingService service = service();
        service.post(600000, dec("1.00"), "PAY", WEEK);
        service.post(123456, dec("2.00"), "PAY", WEEK);
        service.post(100000, dec("3.00"), "PAY", WEEK);

        assertEquals(List.of(posting(600000, "1.00"), posting(999999, "2.00"), posting(100000, "3.00")),
                db.allLedger());
    }
}
