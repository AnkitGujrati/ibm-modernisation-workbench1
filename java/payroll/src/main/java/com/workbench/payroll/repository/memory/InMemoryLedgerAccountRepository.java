package com.workbench.payroll.repository.memory;

import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.repository.LedgerAccountRepository;
import java.util.Optional;

public class InMemoryLedgerAccountRepository implements LedgerAccountRepository {
    private final KeyedTable<Integer, LedgerAccount> table;

    public InMemoryLedgerAccountRepository(InMemoryUnitOfWork unitOfWork) {
        table = new KeyedTable<>("GLACCT", LedgerAccount::number, unitOfWork);
    }

    public void add(LedgerAccount account) {
        table.add(account);
    }

    @Override
    public Optional<LedgerAccount> find(int number) {
        return table.find(number);
    }
}
