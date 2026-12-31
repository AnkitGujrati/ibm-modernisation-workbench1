package com.workbench.attsnd.repository.memory;

import com.workbench.attsnd.repository.RepositoryException;
import java.util.List;
import java.util.Map;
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
            throw new RepositoryException(name + " already has a row with key " + key);
        }
        unitOfWork.onFailure(() -> rows.remove(key));
    }

    void update(R row) {
        K key = keyOf.apply(row);
        R before = existing(key);
        rows.put(key, row);
        unitOfWork.onFailure(() -> rows.put(key, before));
    }

    void delete(K key) {
        R before = existing(key);
        rows.remove(key);
        unitOfWork.onFailure(() -> rows.put(key, before));
    }

    Optional<R> find(K key) {
        return Optional.ofNullable(rows.get(key));
    }

    /** The first row after this key, which itself need not exist. */
    Optional<R> findNext(K key) {
        return Optional.ofNullable(rows.higherEntry(key)).map(Map.Entry::getValue);
    }

    Optional<R> findLast() {
        return Optional.ofNullable(rows.lastEntry()).map(Map.Entry::getValue);
    }

    List<R> all() {
        return List.copyOf(rows.values());
    }

    private R existing(K key) {
        return find(key).orElseThrow(() -> new RepositoryException(name + " has no row with key " + key));
    }
}
