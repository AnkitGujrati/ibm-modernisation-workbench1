package com.workbench.attsnd.model;

/** The counters of the RPG, packed(5:0). */
public final class FiveDigitCounter {
    private static final int CAPACITY = 100_000;

    private FiveDigitCounter() {
    }

    /** ATTSND-R13: 99999 is followed by 0, without an error. */
    public static int next(int counter) {
        return (counter + 1) % CAPACITY;
    }
}
