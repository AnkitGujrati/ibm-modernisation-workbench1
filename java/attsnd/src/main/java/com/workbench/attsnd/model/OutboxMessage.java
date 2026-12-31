package com.workbench.attsnd.model;

import java.time.LocalDateTime;

/**
 * A row of ATOUT: one message to HR, noted before it is sent (ATTSND-R21).
 *
 * @param sequence the order in which the messages were noted
 * @param date the leave or work-from-home day, as the number yyyymmdd
 * @param messageCount the number of this message among those about the same day
 * @param text the complete message, never changed once it is noted
 * @param sentAt when it was put on the queue, as the number yyyymmddhhmmss, or 0 as long as it was not
 */
public record OutboxMessage(long sequence, int employeeNumber, int date, int messageCount, String text, long sentAt) {
    public OutboxMessage {
        sequence = FieldLimits.number(sequence, 15, "AOSEQ");
        employeeNumber = FieldLimits.number(employeeNumber, 7, "AOEMPN");
        date = FieldLimits.number(date, 8, "AODATE");
        messageCount = FieldLimits.number(messageCount, 5, "AOCNT");
        // ATTSND-R19: the longest message has 486 characters, so this limit is never reached.
        text = FieldLimits.text(text, 500, "AOTEXT");
        sentAt = FieldLimits.number(sentAt, 14, "AOSENT");
    }

    public static OutboxMessage unsent(long sequence, SentDay day, String text) {
        return new OutboxMessage(sequence, day.employeeNumber(), day.date(), day.messageCount(), text, 0);
    }

    public boolean isSent() {
        return sentAt != 0;
    }

    public OutboxMessage sentAt(LocalDateTime moment) {
        return new OutboxMessage(sequence, employeeNumber, date, messageCount, text, NumericDate.of(moment));
    }
}
