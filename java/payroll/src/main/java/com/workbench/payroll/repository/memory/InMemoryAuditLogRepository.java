package com.workbench.payroll.repository.memory;

import com.workbench.payroll.model.AuditRecord;
import com.workbench.payroll.repository.AuditLogRepository;
import java.util.List;

public class InMemoryAuditLogRepository implements AuditLogRepository {
    private final AppendOnlyTable<AuditRecord> table;

    public InMemoryAuditLogRepository(InMemoryUnitOfWork unitOfWork) {
        table = new AppendOnlyTable<>(unitOfWork);
    }

    @Override
    public void add(AuditRecord auditRecord) {
        table.add(auditRecord);
    }

    public List<AuditRecord> all() {
        return table.all();
    }
}
