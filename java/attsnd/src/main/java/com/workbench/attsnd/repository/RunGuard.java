package com.workbench.attsnd.repository;

import java.util.Optional;
import java.util.function.Supplier;

/** ATTSND-R23, changed: lets only one run be active at a time. */
public interface RunGuard {
    /**
     * Does the work while no other run can start. The next run is possible as soon as this one ends, also when it
     * breaks off.
     *
     * @return the result of the work, or empty if the lock is in use, normally by another run, and the work was not
     *     started
     */
    <T> Optional<T> runAlone(Supplier<T> run);
}
