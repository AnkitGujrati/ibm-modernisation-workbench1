package com.workbench.payroll.service;

import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.model.LedgerTransaction;
import com.workbench.payroll.repository.LedgerAccountRepository;
import com.workbench.payroll.repository.LedgerTransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;

/** GLPOST-R06: keeps nothing between calls. */
public class LedgerPostingService implements LedgerPosting {
    private static final int SUSPENSE_ACCOUNT = 999999;

    private final LedgerAccountRepository accounts;
    private final LedgerTransactionRepository transactions;
    private final LocalDate jobDate;

    /** @param jobDate the date of the job, which can differ from the current date after midnight */
    public LedgerPostingService(
            LedgerAccountRepository accounts, LedgerTransactionRepository transactions, LocalDate jobDate) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.jobDate = jobDate;
    }

    @Override
    public void post(int account, BigDecimal amount, String source, int reference) {
        // GLPOST-R01: a zero amount is not posted, and the caller is not told.
        if (amount.signum() == 0) {
            return;
        }
        // GLPOST-R04: amount with its sign, source and reference as supplied; no check for an earlier posting.
        // GLPOST-R05: posted on the job date.
        transactions.add(new LedgerTransaction(accountToPost(account), jobDate, amount, source, reference));
    }

    private int accountToPost(int requested) {
        // GLPOST-R02: an open account gets the amount.
        // GLPOST-R03: an unknown or closed account is replaced by the suspense account, without a message.
        return accounts.find(requested)
                .filter(LedgerAccount::isOpen)
                .map(LedgerAccount::number)
                .orElse(SUSPENSE_ACCOUNT);
    }
}
