package com.workbench.payroll.repository.jdbc;

import com.workbench.payroll.model.LedgerTransaction;
import com.workbench.payroll.model.NumericDate;
import com.workbench.payroll.repository.LedgerTransactionRepository;
import java.sql.Connection;

public class JdbcLedgerTransactionRepository implements LedgerTransactionRepository {
    private static final String INSERT =
            "INSERT INTO GLTRAN (GTACCT, GTDATE, GTAMT, GTSRC, GTREF) VALUES (?, ?, ?, ?, ?)";

    private final JdbcTable<LedgerTransaction> table;

    public JdbcLedgerTransactionRepository(Connection connection) {
        table = new JdbcTable<>(connection, "GLTRAN", row -> new LedgerTransaction(
                row.getInt("GTACCT"), NumericDate.fromNumber(row.getInt("GTDATE")), row.getBigDecimal("GTAMT"),
                row.getString("GTSRC"), row.getInt("GTREF")));
    }

    @Override
    public void add(LedgerTransaction transaction) {
        table.changeOne(INSERT, transaction.account(), NumericDate.toNumber(transaction.postingDate()),
                transaction.amount(), transaction.source(), transaction.reference());
    }
}
