package com.workbench.attsnd.service;

import com.workbench.attsnd.model.SentDay;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Writes the message for the HR system. */
final class HrMessage {
    /** ATTSND-R14, changed: the real date. The RPG probably writes 1231-20-26 instead of 2026-12-31. */
    private static final DateTimeFormatter CREATED = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss", Locale.ROOT);

    private HrMessage() {
    }

    /**
     * ATTSND-R18: one line in a fixed form, without blanks between the parts and without an XML declaration.
     *
     * @param day the row of ATSENT that belongs to this message, already with its new message count
     * @param created the local time at which the message is made
     */
    static String text(Verb verb, SentDay day, LocalDateTime created) {
        String root = verb.text() + "Attendance";
        return "<" + root + ">"
                + "<ApplicationArea>"
                + element("Sender", "ATTAPP")
                + element("CreationDateTime", CREATED.format(created))
                + element("BODID", messageNumber(day))
                + "</ApplicationArea>"
                + "<DataArea><" + verb.text() + "/>"
                + "<Attendance>"
                + element("EmployeeID", digits(day.employeeNumber(), 7))
                + element("Date", dayText(day.date()))
                + element("Type", typeText(day.type()))
                // ATTSND-R26: the reason is sent in readable text.
                + element("Reason", escape(trimBlanks(day.reason())))
                + "</Attendance>"
                + "</DataArea>"
                + "</" + root + ">";
    }

    private static String element(String name, String content) {
        return "<" + name + ">" + content + "</" + name + ">";
    }

    /** ATTSND-R12: employee, date and the number of the message among those about this day. */
    private static String messageNumber(SentDay day) {
        return digits(day.employeeNumber(), 7) + "-" + digits(day.date(), 8) + "-" + digits(day.messageCount(), 5);
    }

    /** ATTSND-R16: the digits of yyyymmdd with hyphens, also if they are no existing date. */
    private static String dayText(int yyyymmdd) {
        String digits = digits(yyyymmdd, 8);
        return digits.substring(0, 4) + "-" + digits.substring(4, 6) + "-" + digits.substring(6);
    }

    /**
     * ATTSND-R11: every type but L is WFH. Days of an unknown type are no longer sent, so this only matters for the
     * cancellation of a day that the RPG sent with such a type.
     */
    private static String typeText(String type) {
        return type.equals("L") ? "LEAVE" : "WFH";
    }

    /** Removes blanks in front and at the end, but no other white space, as %TRIM does. */
    private static String trimBlanks(String text) {
        return text.replaceAll("^ +| +\\z", "");
    }

    /** ATTSND-R17, changed: these signs have a meaning in XML. The reader turns them back into the original text. */
    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String digits(int number, int length) {
        return String.format(Locale.ROOT, "%0" + length + "d", number);
    }
}
