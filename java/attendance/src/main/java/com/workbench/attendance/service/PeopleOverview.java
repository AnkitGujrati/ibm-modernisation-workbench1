package com.workbench.attendance.service;

import java.util.List;

/**
 * The list of people with their days in the chosen months.
 *
 * @param fromMonth yyyymm
 * @param toMonth yyyymm, included
 * @param totals the days of the people in the list
 */
public record PeopleOverview(int fromMonth, int toMonth, List<PersonDays> people, DayCounts totals) {
    public PeopleOverview {
        people = List.copyOf(people);
    }
}
