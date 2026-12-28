package com.workbench.payroll.repository.memory;

import com.workbench.payroll.repository.RepositoryException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;

/** Rows of a table with a unique key. They can be read by key order and listed in the order they were added. */
class KeyedTable<K extends Comparable<K>, R> {
    private final Map<K, R> rows = new LinkedHashMap<>();
    private final TreeSet<K> keys = new TreeSet<>();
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
        if (!keys.add(key)) {
            throw new RepositoryException(name + " already has a row with key " + key);
        }
        rows.put(key, row);
        unitOfWork.onFailure(() -> {
            rows.remove(key);
            keys.remove(key);
        });
    }

    void update(R row) {
        K key = keyOf.apply(row);
        R before = rows.get(key);
        if (before == null) {
            throw new RepositoryException(name + " has no row with key " + key);
        }
        rows.put(key, row);
        unitOfWork.onFailure(() -> rows.put(key, before));
    }

    Optional<R> find(K key) {
        return Optional.ofNullable(rows.get(key));
    }

    Optional<R> first() {
        return keys.isEmpty() ? Optional.empty() : find(keys.first());
    }

    Optional<R> after(K key) {
        return Optional.ofNullable(keys.higher(key)).map(rows::get);
    }

    List<R> all() {
        return List.copyOf(rows.values());
    }
}
