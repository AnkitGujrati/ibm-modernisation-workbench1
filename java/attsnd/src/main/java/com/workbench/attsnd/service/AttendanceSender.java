package com.workbench.attsnd.service;

import java.time.LocalDate;
import java.util.Optional;

/** Sends new, changed and deleted leave and work-from-home days to the HR system. Replaces RPG program ATTSND. */
public interface AttendanceSender {
    /**
     * Compares all days with what was sent before and sends one message for each difference.
     *
     * <p>ATTSND-R22: an error ends the run and goes to the caller, without a number of messages. The messages before it
     * stay sent, and the next run sends what is left. ATTSND-R25: running again after a normal end sends nothing.
     *
     * @param jobDate noted in ATSENT as the date last sent
     * @return what was done, or empty if the lock for one run is in use, normally by another run; then nothing was
     *     sent (ATTSND-R23)
     */
    Optional<SendResult> run(LocalDate jobDate);
}
