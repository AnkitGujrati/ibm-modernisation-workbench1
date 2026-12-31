package com.workbench.attendance.service;

/** Whole days of leave and of work from home. */
public record DayCounts(int leave, int workFromHome) {
    public boolean isEmpty() {
        return leave == 0 && workFromHome == 0;
    }
}
