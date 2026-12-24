package com.workbench.payroll.repository;

import com.workbench.payroll.model.LedgerAccount;
import java.util.Optional;

/** GLACCT, the ledger accounts. */
public interface LedgerAccountRepository {
    Optional<LedgerAccount> find(int number);
}
