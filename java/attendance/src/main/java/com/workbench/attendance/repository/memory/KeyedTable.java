package com.workbench.attendance.repository.memory;

import com.workbench.attendance.repository.RepositoryException;
import com.workbench.attendance.repository.RowInUseException;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;

/** Rows of a table with a unique key, in key order. */
class KeyedTable<K extends Comparable<K>, R> {
    private final TreeMap<K, R> rows = new TreeMap<>();
    private final String name;
    private final Function<R, K> keyOf;
    private final InMemoryUnitOfWork unitOfWork;

    KeyedTable(String name, Function<R, K> keyOf, InMemoryUnitOfWork unitOfWork) {
        this.name = name;
        this.keyOf = keyOf;
        this.unitOfWork = unitOfWork;
    }

    void add(R row) {
        K key = keyOf.apply(row);
        if (rows.putIfAbsent(key, row) != null) {
            throw new RowInUseException(name + " already has a row with key " + key);
        }
        unitOfWork.onFailure(() -> rows.remove(key));
    }

    void update(R row) {
        K key = keyOf.apply(row);
        R before = rows.replace(key, row);
        checkFound(before, key);
        unitOfWork.onFailure(() -> rows.put(key, before));
    }

    void delete(K key) {
        R before = rows.remove(key);
        checkFound(before, key);
        unitOfWork.onFailure(() -> rows.put(key, before));
    }

    Optional<R> find(K key) {
        return Optional.ofNullable(rows.get(key));
    }

    /** Returns the rows from the first to the last key, both included. */
    List<R> between(K first, K last) {
        return first.compareTo(last) > 0 ? List.of() : List.copyOf(rows.subMap(first, true, last, true).values());
    }

    List<R> all() {
        return List.copyOf(rows.values());
    }

    private void checkFound(R row, K key) {
        if (row == null) {
            throw new RepositoryException(name + " has no row with key " + key);
        }
    }
}
