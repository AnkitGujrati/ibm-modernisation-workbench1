package com.workbench.payroll.repository.jdbc;

import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.repository.LedgerAccountRepository;
import java.sql.Connection;
import java.util.Optional;

public class JdbcLedgerAccountRepository implements LedgerAccountRepository {
    private static final String FIND = "SELECT GAACCT, GANAME, GASTAT FROM GLACCT WHERE GAACCT = ?";

    private final JdbcTable<LedgerAccount> table;
    private final String find;

    public JdbcLedgerAccountRepository(Connection connection, SqlDialect dialect) {
        table = new JdbcTable<>(connection, "GLACCT", row -> new LedgerAccount(
                row.getInt("GAACCT"), row.getString("GANAME"), row.getString("GASTAT")));
        // GLPOST opens GLACCT for input only, so a locked account does not hold up the posting.
        find = dialect.readWithoutWaiting(FIND);
    }

    @Override
    public Optional<LedgerAccount> find(int number) {
        return table.find(find, number);
    }
}
