package com.workbench.payroll.repository.jdbc;

import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.repository.LedgerAccountRepository;
import java.sql.Connection;
import java.util.Optional;

public class JdbcLedgerAccountRepository implements LedgerAccountRepository {
    private static final String FIND = "SELECT GAACCT, GANAME, GASTAT FROM GLACCT WHERE GAACCT = ?";

    private final JdbcTable<LedgerAccount> table;

    public JdbcLedgerAccountRepository(Connection connection) {
        table = new JdbcTable<>(connection, "GLACCT", row -> new LedgerAccount(
                row.getInt("GAACCT"), row.getString("GANAME"), row.getString("GASTAT")));
    }

    @Override
    public Optional<LedgerAccount> find(int number) {
        return table.find(FIND, number);
    }
}
