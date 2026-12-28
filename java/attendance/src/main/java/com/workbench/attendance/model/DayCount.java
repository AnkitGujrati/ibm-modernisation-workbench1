package com.workbench.attendance.model;

/** Whole days of leave and work from home. */
public record DayCount(int leave, int workFromHome) {
    public boolean hasDays() {
        return leave > 0 || workFromHome > 0;
    }
}
