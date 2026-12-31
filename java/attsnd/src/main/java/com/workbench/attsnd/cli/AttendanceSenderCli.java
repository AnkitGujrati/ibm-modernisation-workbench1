package com.workbench.attsnd.cli;

import com.workbench.attsnd.queue.FileMessageQueue;
import com.workbench.attsnd.service.AttendanceSender;
import com.workbench.attsnd.service.AttendanceSenderService;
import com.workbench.attsnd.service.JobMessage;
import com.workbench.attsnd.service.SendResult;
import java.io.PrintStream;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Supplier;

/** Sends the days of ATDAY.csv to a file instead of the queue, to compare the Java with the RPG on the same data. */
public final class AttendanceSenderCli {
    private static final String USAGE = """
            Usage: AttendanceSenderCli <folder> [--date yyyymmdd] [--time hhmmss]
              The folder has ATDAY.csv, ATSENT.csv and, if it exists, ATOUT.csv.
              Messages are added to QUEUE.txt; ATSENT.csv and ATOUT.csv are written back.
              --date   job date, today if left out
              --time   time in every message, on the job date; the real moment if left out""";
    private static final int OK = 0;
    private static final int FAILED = 1;
    private static final int WRONG_USE = 2;
    private static final int ANOTHER_RUN = 3;

    private AttendanceSenderCli() {
    }

    public static void main(String[] args) {
        System.exit(run(args, LocalDateTime::now, System.out, System.err));
    }

    /**
     * Returns the exit code: 0 done, 1 the data is wrong or the run broke off, 2 wrong arguments, 3 another run is
     * active and nothing was sent.
     */
    static int run(String[] args, Supplier<LocalDateTime> systemClock, PrintStream output, PrintStream errors) {
        CliOptions options;
        try {
            options = CliOptions.parse(args, systemClock);
        } catch (RuntimeException e) {
            errors.println(e.getMessage());
            errors.println(USAGE);
            return WRONG_USE;
        }
        try {
            Optional<SendResult> result = sender(options).run(options.jobDate());
            if (result.isEmpty()) {
                output.println(JobMessage.ANOTHER_RUN_IS_ACTIVE);
                return ANOTHER_RUN;
            }
            JobMessage.lines(result.get()).forEach(output::println);
            return OK;
        } catch (RuntimeException e) {
            // ATTSND-R24: after an error there is no number.
            errors.println("The run stopped: " + e.getMessage());
            return FAILED;
        }
    }

    private static AttendanceSender sender(CliOptions options) {
        TableFolder tables = new TableFolder(options.folder());
        return new AttendanceSenderService(tables.days(), tables.sentDays(), tables.outbox(), tables.unitOfWork(),
                new FileMessageQueue(options.folder().resolve("QUEUE.txt")), tables, options.clock());
    }
}
