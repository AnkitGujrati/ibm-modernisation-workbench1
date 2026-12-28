package com.workbench.attendance.cli;

import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.repository.memory.InMemoryAttendanceDayRepository;
import com.workbench.attendance.repository.memory.InMemoryPersonRepository;
import com.workbench.attendance.repository.memory.InMemoryUnitOfWork;
import com.workbench.attendance.service.AttendanceMenuService;
import com.workbench.attendance.service.DayCounter;
import com.workbench.attendance.service.DayCounterService;
import com.workbench.attendance.service.DayEntry;
import com.workbench.attendance.service.DayEntryService;
import com.workbench.attendance.service.DayInquiry;
import com.workbench.attendance.service.DayInquiryService;
import com.workbench.attendance.service.DayReporting;
import com.workbench.attendance.service.DayReportingService;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Set;

/**
 * Runs an attendance step on tables in CSV files, to compare the Java with the RPG on the same data.
 *
 * <p>The steps attcnt and attrpt only read ATEMP.csv and ATDAY.csv, so these are not written back. Their parameters are
 * those of the RPG program, in the same order. The result is COUNT.csv for ATTCNT and REPORT.csv for ATTRPT.
 *
 * <p>The step session runs a program with screens. It answers them with the user actions in SESSION.tsv, writes what
 * was shown and printed to SCREENS.tsv, and writes ATDAY.csv back, sorted by key. The rows in the optional file
 * LOCKED.csv are held by another job.
 */
public final class AttendanceCli {
    private static final String USAGE = String.join(System.lineSeparator(),
            "Usage: AttendanceCli attcnt <dataDir> <employee> <fromMonth yyyymm> <toMonth yyyymm>",
            "       AttendanceCli attrpt <dataDir> <fromMonth yyyymm> <toMonth yyyymm>",
            "       AttendanceCli session <dataDir> <attmnu|attent|attinq> [<firstMonth yyyymm> <lastMonth yyyymm>]");
    private static final Set<String> SCREEN_PROGRAMS = Set.of("attmnu", "attent", "attinq");
    private static final int OK = 0;
    private static final int FAILED = 1;
    private static final int WRONG_USE = 2;

    private final AttendanceFiles files;

    private AttendanceCli(AttendanceFiles files) {
        this.files = files;
    }

    public static void main(String[] args) {
        System.exit(run(args, System.err));
    }

    /** Returns the exit code: 0 done, 1 the step failed, 2 wrong arguments. */
    static int run(String[] args, PrintStream errors) {
        Runnable step;
        try {
            step = step(args);
        } catch (IllegalArgumentException e) {
            errors.println(e.getMessage());
            errors.println(USAGE);
            return WRONG_USE;
        }
        try {
            step.run();
            return OK;
        } catch (RuntimeException e) {
            errors.println(args[0] + " stopped: " + e);
            return FAILED;
        }
    }

    private static Runnable step(String[] args) {
        String name = args.length == 0 ? "" : args[0];
        if (name.equals("attcnt") && args.length == 5) {
            AttendanceCli cli = new AttendanceCli(new AttendanceFiles(Path.of(args[1])));
            int employeeNumber = Integer.parseInt(args[2]);
            int fromMonth = Integer.parseInt(args[3]);
            int toMonth = Integer.parseInt(args[4]);
            return () -> cli.countDays(employeeNumber, fromMonth, toMonth);
        }
        if (name.equals("attrpt") && args.length == 4) {
            AttendanceCli cli = new AttendanceCli(new AttendanceFiles(Path.of(args[1])));
            int fromMonth = Integer.parseInt(args[2]);
            int toMonth = Integer.parseInt(args[3]);
            return () -> cli.printReport(fromMonth, toMonth);
        }
        if (name.equals("session") && (args.length == 3 || args.length == 5) && SCREEN_PROGRAMS.contains(args[2])) {
            AttendanceCli cli = new AttendanceCli(new AttendanceFiles(Path.of(args[1])));
            AttendancePeriod period = args.length == 3
                    ? AttendancePeriod.DEFAULT
                    : AttendancePeriod.ofMonths(Integer.parseInt(args[3]), Integer.parseInt(args[4]));
            return () -> cli.replaySession(args[2], period);
        }
        throw new IllegalArgumentException("Unknown step or wrong number of arguments");
    }

    private void countDays(int employeeNumber, int fromMonth, int toMonth) {
        DayCounterService dayCounter = new DayCounterService(loadDays(new InMemoryUnitOfWork()));
        files.writeCount(employeeNumber, fromMonth, toMonth, dayCounter.count(employeeNumber, fromMonth, toMonth));
    }

    private void printReport(int fromMonth, int toMonth) {
        InMemoryUnitOfWork unitOfWork = new InMemoryUnitOfWork();
        new DayReportingService(loadPeople(unitOfWork), new DayCounterService(loadDays(unitOfWork)), files::writeReport)
                .run(fromMonth, toMonth);
    }

    private void replaySession(String program, AttendancePeriod period) {
        InMemoryUnitOfWork unitOfWork = new InMemoryUnitOfWork();
        InMemoryPersonRepository people = loadPeople(unitOfWork);
        InMemoryAttendanceDayRepository storedDays = loadDays(unitOfWork);
        AttendanceDayRepository days = new LockedDayRepository(storedDays, files.readLockedDays());
        ScriptedScreens screens = new ScriptedScreens(files.readSession());

        DayCounter dayCounter = new DayCounterService(days);
        DayEntry dayEntry = new DayEntryService(people, days, unitOfWork, period);
        DayInquiry dayInquiry = new DayInquiryService(people, dayCounter, period);
        DayReporting dayReporting = new DayReportingService(people, dayCounter, screens);
        try {
            switch (program) {
                case "attent" -> dayEntry.run(screens);
                case "attinq" -> dayInquiry.run(screens);
                default -> new AttendanceMenuService(dayEntry, dayInquiry, dayReporting, period).run(screens);
            }
        } finally {
            // Also after a failure: what was shown and saved before it.
            files.writeScreens(screens.shown());
            files.writeDays(storedDays.all());
        }
    }

    private InMemoryPersonRepository loadPeople(InMemoryUnitOfWork unitOfWork) {
        InMemoryPersonRepository people = new InMemoryPersonRepository(unitOfWork);
        files.readPeople().forEach(people::add);
        return people;
    }

    private InMemoryAttendanceDayRepository loadDays(InMemoryUnitOfWork unitOfWork) {
        InMemoryAttendanceDayRepository days = new InMemoryAttendanceDayRepository(unitOfWork);
        files.readDays().forEach(days::add);
        return days;
    }
}
