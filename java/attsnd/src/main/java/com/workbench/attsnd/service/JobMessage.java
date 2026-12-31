package com.workbench.attsnd.service;

import com.workbench.attsnd.model.DayKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What the job reports at its end. Replaces the message of CL program ATTSNDC. */
public final class JobMessage {
    public static final String ANOTHER_RUN_IS_ACTIVE = "Another run is active: nothing was sent to HR";

    private JobMessage() {
    }

    /**
     * ATTSND-R24, changed: the number of messages with leading zeros, also when there were none, and then one line for
     * each day that was not sent because of its type.
     */
    public static List<String> lines(SendResult result) {
        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.ROOT, "Messages sent to HR: %05d", result.messagesSent()));
        for (DayKey day : result.daysNotSent()) {
            lines.add(String.format(Locale.ROOT, "Not sent, the type is not L or W: employee %d, date %08d",
                    day.employeeNumber(), day.date()));
        }
        return lines;
    }
}
