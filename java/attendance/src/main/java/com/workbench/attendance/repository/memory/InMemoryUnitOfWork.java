package com.workbench.attendance.repository.memory;

import com.workbench.attendance.repository.UnitOfWork;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Supplier;

/** Undoes the changes of the in-memory tables that were created with it when the work fails. */
public class InMemoryUnitOfWork implements UnitOfWork {
    private final Deque<Runnable> undoSteps = new ArrayDeque<>();
    private boolean active;

    @Override
    public <T> T execute(Supplier<T> work) {
        if (active) {
            throw new IllegalStateException("A unit of work is already running");
        }
        active = true;
        try {
            T result = work.get();
            undoSteps.clear();
            return result;
        } finally {
            // Empty after success, so this undoes only failed work, latest change first.
            while (!undoSteps.isEmpty()) {
                undoSteps.pop().run();
            }
            active = false;
        }
    }

    /** Called by a table after each change. A change outside a unit of work is final at once. */
    void onFailure(Runnable undoStep) {
        if (active) {
            undoSteps.push(undoStep);
        }
    }
}
