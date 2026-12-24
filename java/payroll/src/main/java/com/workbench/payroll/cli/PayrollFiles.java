package com.workbench.payroll.cli;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.model.LedgerTransaction;
import com.workbench.payroll.model.NumericDate;
import com.workbench.payroll.model.PayRecord;
import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.service.PayRegisterLine;
import com.workbench.payroll.service.PayRegisterReport;
import com.workbench.payroll.service.PayRegisterTotals;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The payroll tables as CSV files in one folder, with the columns of the DDS. */
class PayrollFiles {
    private final CsvFile employees;
    private final CsvFile timeCards;
    private final CsvFile payHistory;
    private final CsvFile accounts;
    private final CsvFile transactions;
    private final CsvFile register;

    PayrollFiles(Path folder) {
        employees = new CsvFile(folder.resolve("EMPMAST.csv"), "EMEMPN,EMNAME,EMDEPT,EMRATE,EMSTAT,EMTYPE,EMSAL");
        timeCards = new CsvFile(folder.resolve("TIMECARD.csv"), "TCEMPN,TCWEEK,TCHRS,TCOT,TCSTAT");
        payHistory = new CsvFile(folder.resolve("PAYHIST.csv"), "PYEMPN,PYWEEK,PYGROS,PYTAX,PYNET");
        accounts = new CsvFile(folder.resolve("GLACCT.csv"), "GAACCT,GANAME,GASTAT");
        transactions = new CsvFile(folder.resolve("GLTRAN.csv"), "GTACCT,GTDATE,GTAMT,GTSRC,GTREF");
        register = new CsvFile(folder.resolve("REGISTER.csv"), "PYEMPN,EMNAME,PYGROS,PYTAX,PYNET");
    }

    List<Employee> readEmployees() {
        return employees.read(v -> new Employee(Integer.parseInt(v[0]), v[1], v[2], new BigDecimal(v[3]), v[4], v[5],
                new BigDecimal(v[6])));
    }

    List<TimeCard> readTimeCards() {
        return timeCards.read(v -> new TimeCard(Integer.parseInt(v[0]), Integer.parseInt(v[1]), new BigDecimal(v[2]),
                new BigDecimal(v[3]), v[4]));
    }

    void writeTimeCards(List<TimeCard> rows) {
        timeCards.write(rows, r -> List.of(
                r.employeeNumber(), r.week(), r.normalHours().toPlainString(), r.overtimeHours().toPlainString(),
                r.status()));
    }

    List<PayRecord> readPayHistory() {
        return payHistory.read(v -> new PayRecord(Integer.parseInt(v[0]), Integer.parseInt(v[1]),
                new BigDecimal(v[2]), new BigDecimal(v[3]), new BigDecimal(v[4])));
    }

    void writePayHistory(List<PayRecord> rows) {
        payHistory.write(rows, r -> List.of(r.employeeNumber(), r.week(), r.gross().toPlainString(),
                r.tax().toPlainString(), r.net().toPlainString()));
    }

    List<LedgerAccount> readAccounts() {
        return accounts.read(v -> new LedgerAccount(Integer.parseInt(v[0]), v[1], v[2]));
    }

    List<LedgerTransaction> readTransactions() {
        return transactions.read(v -> new LedgerTransaction(Integer.parseInt(v[0]),
                NumericDate.fromNumber(Integer.parseInt(v[1])), new BigDecimal(v[2]), v[3], Integer.parseInt(v[4])));
    }

    void writeTransactions(List<LedgerTransaction> rows) {
        transactions.write(rows, r -> List.of(r.account(), NumericDate.toNumber(r.postingDate()),
                r.amount().toPlainString(), r.source(), r.reference()));
    }

    /** One line per pay record and a last line with the totals. */
    void writeRegister(PayRegisterReport report) {
        List<List<Object>> rows = new ArrayList<>();
        for (PayRegisterLine line : report.lines()) {
            rows.add(registerRow(line.employeeNumber(), line.employeeName(), line.gross(), line.tax(), line.net()));
        }
        PayRegisterTotals totals = report.totals();
        rows.add(registerRow("TOTAL", "", totals.gross(), totals.tax(), totals.net()));
        register.write(rows, row -> row);
    }

    private static List<Object> registerRow(
            Object first, String name, BigDecimal gross, BigDecimal tax, BigDecimal net) {
        return List.of(first, name, gross.toPlainString(), tax.toPlainString(), net.toPlainString());
    }
}
