package com.workbench.attsnd.service;

import com.workbench.attsnd.model.DayKey;
import java.util.List;

/**
 * What one run did.
 *
 * @param messagesSent PCOUNT of the RPG: the messages put on the queue, those left by a broken run included. It has
 *     five digits, see FiveDigitCounter
 * @param daysNotSent the days that were not sent because their type is not L or W, by person and date
 */
public record SendResult(int messagesSent, List<DayKey> daysNotSent) {
    public SendResult {
        daysNotSent = List.copyOf(daysNotSent);
    }
}
