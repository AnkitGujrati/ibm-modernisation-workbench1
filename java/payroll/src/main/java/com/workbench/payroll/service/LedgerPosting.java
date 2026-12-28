package com.workbench.payroll.service;

import java.math.BigDecimal;

/** Writes one ledger transaction. Replaces RPG program GLPOST. */
public interface LedgerPosting {
    /**
     * @param account requested account, at most 6 digits
     * @param amount positive for a debit, negative for a credit; at most 9 digits before and 2 after the point
     * @param source where the posting comes from, at most 3 characters
     * @param reference reference number, at most 7 digits
     */
    void post(int account, BigDecimal amount, String source, int reference);
}
