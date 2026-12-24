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
import java.util.List;

/** All payroll tables of one store: the repositories under test, and a direct way to fill and read the rows. */
public interface PayrollTables extends AutoCloseable {
    EmployeeRepository employees();

    TimeCardRepository timeCards();

    PayHistoryRepository payHistory();

    LedgerAccountRepository accounts();

    LedgerTransactionRepository ledger();

    AuditLogRepository auditLog();

    UnitOfWork unitOfWork();

    void add(Employee row);

    void add(TimeCard row);

    void add(PayRecord row);

    void add(LedgerAccount row);

    /** By employee number. */
    List<Employee> allEmployees();

    /** By week and employee number. */
    List<TimeCard> allTimeCards();

    /** In the order in which they were written, like the two lists below. */
    List<PayRecord> allPayHistory();

    List<LedgerTransaction> allLedger();

    List<AuditRecord> allAuditLog();

    @Override
    void close();
}
