package com.workbench.attendance.repository;

import java.util.function.Supplier;

/** Runs updates that belong together: all of them are saved, or none. */
public interface UnitOfWork {

    /**
     * Runs the work and saves it. If the work fails, everything it changed is undone and the error is passed on.
     *
     * @throws IllegalStateException if a unit of work is already running
     */
    <T> T execute(Supplier<T> work);

    default void execute(Runnable work) {
        execute(() -> {
            work.run();
            return null;
        });
    }
}
