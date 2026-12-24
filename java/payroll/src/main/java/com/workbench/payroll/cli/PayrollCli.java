package com.workbench.payroll.cli;

import com.workbench.payroll.model.NumericDate;
import com.workbench.payroll.repository.memory.InMemoryEmployeeRepository;
import com.workbench.payroll.repository.memory.InMemoryLedgerAccountRepository;
import com.workbench.payroll.repository.memory.InMemoryLedgerTransactionRepository;
import com.workbench.payroll.repository.memory.InMemoryPayHistoryRepository;
import com.workbench.payroll.repository.memory.InMemoryTimeCardRepository;
import com.workbench.payroll.repository.memory.InMemoryUnitOfWork;
import com.workbench.payroll.service.LedgerPostingService;
import com.workbench.payroll.service.PayCalculationService;
import com.workbench.payroll.service.PayRegisterService;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.LocalDate;

/** Runs a payroll step on tables in CSV files, to compare the Java with the RPG on the same data. */
public final class PayrollCli {
    private static final String USAGE = "Usage: PayrollCli <paycalc|payreg|payroll> <dataDir> <week> <jobDate yyyymmdd>";
    private static final int OK = 0;
    private static final int FAILED = 1;
    private static final int WRONG_USE = 2;

    private final PayrollFiles files;
    private final int week;
    private final LocalDate jobDate;

    private PayrollCli(PayrollFiles files, int week, LocalDate jobDate) {
        this.files = files;
        this.week = week;
        this.jobDate = jobDate;
    }

    public static void main(String[] args) {
        System.exit(run(args, System.err));
    }

    /** Returns the exit code: 0 done, 1 the step failed, 2 wrong arguments. */
    static int run(String[] args, PrintStream errors) {
        if (args.length != 4) {
            errors.println(USAGE);
            return WRONG_USE;
        }
        PayrollCli cli;
        try {
            cli = new PayrollCli(new PayrollFiles(Path.of(args[1])), Integer.parseInt(args[2]),
                    NumericDate.fromNumber(Integer.parseInt(args[3])));
        } catch (IllegalArgumentException e) {
            errors.println(e.getMessage());
            errors.println(USAGE);
            return WRONG_USE;
        }
        try {
            switch (args[0]) {
                case "paycalc" -> cli.calculatePay();
                case "payreg" -> cli.printRegister();
                case "payroll" -> {
                    cli.calculatePay();
                    cli.printRegister();
                }
                default -> {
                    errors.println(USAGE);
                    return WRONG_USE;
                }
            }
            return OK;
        } catch (RuntimeException e) {
            errors.println(args[0] + " stopped: " + e);
            return FAILED;
        }
    }

    private void calculatePay() {
        InMemoryUnitOfWork unitOfWork = new InMemoryUnitOfWork();
        InMemoryEmployeeRepository employees = loadEmployees(unitOfWork);
        InMemoryTimeCardRepository timeCards = new InMemoryTimeCardRepository(unitOfWork);
        files.readTimeCards().forEach(timeCards::add);
        InMemoryPayHistoryRepository payHistory = loadPayHistory(unitOfWork);
        try {
            new PayCalculationService(timeCards, employees, payHistory, unitOfWork).run(week);
        } finally {
            // Also after a failure: cards settled before it stay saved.
            files.writePayHistory(payHistory.all());
            files.writeTimeCards(timeCards.all());
        }
    }

    private void printRegister() {
        InMemoryUnitOfWork unitOfWork = new InMemoryUnitOfWork();
        InMemoryLedgerAccountRepository accounts = new InMemoryLedgerAccountRepository(unitOfWork);
        files.readAccounts().forEach(accounts::add);
        InMemoryLedgerTransactionRepository transactions = new InMemoryLedgerTransactionRepository(unitOfWork);
        files.readTransactions().forEach(transactions::add);
        LedgerPostingService ledger = new LedgerPostingService(accounts, transactions, jobDate);
        new PayRegisterService(loadPayHistory(unitOfWork), loadEmployees(unitOfWork), files::writeRegister, ledger,
                unitOfWork, jobDate).run(week);
        files.writeTransactions(transactions.all());
    }

    private InMemoryEmployeeRepository loadEmployees(InMemoryUnitOfWork unitOfWork) {
        InMemoryEmployeeRepository employees = new InMemoryEmployeeRepository(unitOfWork);
        files.readEmployees().forEach(employees::add);
        return employees;
    }

    private InMemoryPayHistoryRepository loadPayHistory(InMemoryUnitOfWork unitOfWork) {
        InMemoryPayHistoryRepository payHistory = new InMemoryPayHistoryRepository(unitOfWork);
        files.readPayHistory().forEach(payHistory::add);
        return payHistory;
    }
}
