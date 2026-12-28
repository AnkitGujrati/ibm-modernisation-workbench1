package com.workbench.payroll.repository.memory;

import com.workbench.payroll.model.PayRecord;
import com.workbench.payroll.repository.PayHistoryRepository;
import java.util.List;

public class InMemoryPayHistoryRepository implements PayHistoryRepository {
    private final AppendOnlyTable<PayRecord> table;

    public InMemoryPayHistoryRepository(InMemoryUnitOfWork unitOfWork) {
        table = new AppendOnlyTable<>(unitOfWork);
    }

    @Override
    public void add(PayRecord payRecord) {
        table.add(payRecord);
    }

    @Override
    public List<PayRecord> findByWeek(int week) {
        return table.all().stream().filter(row -> row.week() == week).toList();
    }

    public List<PayRecord> all() {
        return table.all();
    }
}
