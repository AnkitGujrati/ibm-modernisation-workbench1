package com.workbench.payroll.repository.memory;

import java.util.ArrayList;
import java.util.List;

/** Rows of a table without a key, in the order in which they were added. */
class AppendOnlyTable<R> {
    private final List<R> rows = new ArrayList<>();
    private final InMemoryUnitOfWork unitOfWork;

    AppendOnlyTable(InMemoryUnitOfWork unitOfWork) {
        this.unitOfWork = unitOfWork;
    }

    void add(R row) {
        rows.add(row);
        unitOfWork.onFailure(() -> rows.remove(rows.size() - 1));
    }

    List<R> all() {
        return List.copyOf(rows);
    }
}
