package com.workbench.attsnd.support;

import com.workbench.attsnd.model.AttendanceDay;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A strict receiver: takes the messages in the order of the queue and keeps the days. It accepts a number that it knows
 * only with exactly the same text, and complains about a change or cancellation of a day that it does not have.
 * What the real HR system does is not known (scope.md, gap 1).
 */
public class HrSystem {
    private final Map<String, String> days = new TreeMap<>();
    private final Map<String, String> textByNumber = new HashMap<>();

    /** The days that HR has after these messages: employee and date, and what is planned. */
    public static Map<String, String> replay(List<String> queue) {
        HrSystem hr = new HrSystem();
        queue.forEach(hr::receive);
        return hr.days;
    }

    private void receive(String text) {
        HrMessageReader message = HrMessageReader.read(text);
        String known = textByNumber.putIfAbsent(message.number(), text);
        if (known != null) {
            if (!known.equals(text)) {
                throw new AssertionError("one number, two messages:\n" + known + "\n" + text);
            }
            return;
        }
        String day = message.employee() + " " + message.date();
        boolean has = days.containsKey(day);
        if (has == message.kind().equals("Process")) {
            throw new AssertionError("HR " + (has ? "already has " : "does not have ") + day + ": " + text);
        }
        if (message.kind().equals("Cancel")) {
            days.remove(day);
        } else {
            days.put(day, message.type() + " " + message.reason());
        }
    }

    /** What HR should have: every day of ATDAY that is leave (L) or work from home (W). */
    public static Map<String, String> expected(List<AttendanceDay> table) {
        Map<String, String> days = new TreeMap<>();
        for (AttendanceDay d : table) {
            if ("L".equals(d.type()) || "W".equals(d.type())) {
                String date = String.valueOf(d.date());
                days.put(String.format("%07d %s-%s-%s", d.employeeNumber(), date.substring(0, 4), date.substring(4, 6),
                        date.substring(6)), ("L".equals(d.type()) ? "LEAVE " : "WFH ") + d.reason());
            }
        }
        return days;
    }
}
