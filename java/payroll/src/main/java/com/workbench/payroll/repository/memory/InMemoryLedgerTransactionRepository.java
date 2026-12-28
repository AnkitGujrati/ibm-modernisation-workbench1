package com.workbench.payroll.repository.memory;

import com.workbench.payroll.model.LedgerTransaction;
import com.workbench.payroll.repository.LedgerTransactionRepository;
import java.util.List;

public class InMemoryLedgerTransactionRepository implements LedgerTransactionRepository {
    private final AppendOnlyTable<LedgerTransaction> table;

    public InMemoryLedgerTransactionRepository(InMemoryUnitOfWork unitOfWork) {
        table = new AppendOnlyTable<>(unitOfWork);
    }

    @Override
    public void add(LedgerTransaction transaction) {
        table.add(transaction);
    }

    public List<LedgerTransaction> all() {
        return table.all();
    }
}
