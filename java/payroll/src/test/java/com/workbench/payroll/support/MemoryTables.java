package com.workbench.payroll.support;

import com.workbench.payroll.model.AuditRecord;
import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.model.LedgerTransaction;
import com.workbench.payroll.model.PayRecord;
import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.repository.AuditLogRepository;
import com.workbench.payroll.repository.EmployeeRepository;
import com.workbench.payroll.repository.LedgerAccountRepository;
import com.workbench.payroll.repository.LedgerTransactionRepository;
import com.workbench.payroll.repository.PayHistoryRepository;
import com.workbench.payroll.repository.TimeCardRepository;
import com.workbench.payroll.repository.UnitOfWork;
import com.workbench.payroll.repository.memory.InMemoryAuditLogRepository;
import com.workbench.payroll.repository.memory.InMemoryEmployeeRepository;
import com.workbench.payroll.repository.memory.InMemoryLedgerAccountRepository;
import com.workbench.payroll.repository.memory.InMemoryLedgerTransactionRepository;
import com.workbench.payroll.repository.memory.InMemoryPayHistoryRepository;
import com.workbench.payroll.repository.memory.InMemoryTimeCardRepository;
import com.workbench.payroll.repository.memory.InMemoryUnitOfWork;
import java.util.Comparator;
import java.util.List;

public class MemoryTables implements PayrollTables {
    private final InMemoryUnitOfWork unitOfWork = new InMemoryUnitOfWork();
    private final InMemoryEmployeeRepository employees = new InMemoryEmployeeRepository(unitOfWork);
    private final InMemoryTimeCardRepository timeCards = new InMemoryTimeCardRepository(unitOfWork);
    private final InMemoryPayHistoryRepository payHistory = new InMemoryPayHistoryRepository(unitOfWork);
    private final InMemoryLedgerAccountRepository accounts = new InMemoryLedgerAccountRepository(unitOfWork);
    private final InMemoryLedgerTransactionRepository ledger = new InMemoryLedgerTransactionRepository(unitOfWork);
    private final InMemoryAuditLogRepository auditLog = new InMemoryAuditLogRepository(unitOfWork);

    @Override public EmployeeRepository employees() { return employees; }

    @Override public TimeCardRepository timeCards() { return timeCards; }

    @Override public PayHistoryRepository payHistory() { return payHistory; }

    @Override public LedgerAccountRepository accounts() { return accounts; }

    @Override public LedgerTransactionRepository ledger() { return ledger; }

    @Override public AuditLogRepository auditLog() { return auditLog; }

    @Override public UnitOfWork unitOfWork() { return unitOfWork; }

    @Override public void add(Employee row) { employees.add(row); }

    @Override public void add(TimeCard row) { timeCards.add(row); }

    @Override public void add(PayRecord row) { payHistory.add(row); }

    @Override public void add(LedgerAccount row) { accounts.add(row); }

    @Override public List<Employee> allEmployees() {
        return employees.all().stream().sorted(Comparator.comparingInt(Employee::number)).toList();
    }

    @Override public List<TimeCard> allTimeCards() {
        return timeCards.all().stream().sorted(Comparator.comparing(TimeCard::key)).toList();
    }

    @Override public List<PayRecord> allPayHistory() { return payHistory.all(); }

    @Override public List<LedgerTransaction> allLedger() { return ledger.all(); }

    @Override public List<AuditRecord> allAuditLog() { return auditLog.all(); }

    @Override public void close() { }
}
