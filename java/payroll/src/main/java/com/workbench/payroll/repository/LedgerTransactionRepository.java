package com.workbench.payroll.repository;

import com.workbench.payroll.model.LedgerTransaction;

/** GLTRAN, the ledger transactions. */
public interface LedgerTransactionRepository {
    void add(LedgerTransaction transaction);
}
