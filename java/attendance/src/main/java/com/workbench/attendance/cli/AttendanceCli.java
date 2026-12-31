package com.workbench.attendance.cli;

import com.workbench.attendance.repository.memory.InMemoryAttendanceDayRepository;
import com.workbench.attendance.repository.memory.InMemoryPersonRepository;
import com.workbench.attendance.repository.memory.InMemoryUnitOfWork;
import com.workbench.attendance.service.AttendanceMenuService;
import com.workbench.attendance.service.AttendanceReportService;
import com.workbench.attendance.service.DayCountService;
import com.workbench.attendance.service.DayCounter;
import com.workbench.attendance.service.DayEntry;
import com.workbench.attendance.service.DayEntryService;
import com.workbench.attendance.service.DayInquiry;
import com.workbench.attendance.service.DayInquiryService;
import java.io.PrintStream;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Set;

/** Runs an attendance program on tables in CSV files, to compare the Java with the RPG on the same data. */
public final class AttendanceCli {
    private static final String USAGE = """
            Usage: AttendanceCli attrpt <dataDir> <from yyyymm> <to yyyymm>
                   AttendanceCli session <dataDir> <attent|attinq|attmnu>""";
    private static final Set<String> SESSION_PROGRAMS = Set.of("attent", "attinq", "attmnu");
    private static final int OK = 0;
    private static final int FAILED = 1;
    private static final int WRONG_USE = 2;

    private final Path folder;
    private final AttendanceFiles files;
    private final InMemoryUnitOfWork unitOfWork = new InMemoryUnitOfWork();
    private final InMemoryPersonRepository people = new InMemoryPersonRepository(unitOfWork);
    private final InMemoryAttendanceDayRepository days = new InMemoryAttendanceDayRepository(unitOfWork);
    private final DayCounter dayCounter = new DayCountService(days);

    /** Reads the tables. */
    private AttendanceCli(Path folder) {
        this.folder = folder;
        files = new AttendanceFiles(folder);
        files.readPeople().forEach(people::add);
        files.readDays().forEach(days::insert);
    }

    public static void main(String[] args) {
        System.exit(run(args, System.err));
    }

    /** Returns the exit code: 0 done, 1 the data is wrong or the program failed, 2 wrong arguments. */
    static int run(String[] args, PrintStream errors) {
        if (!isReport(args) && !isSession(args)) {
            errors.println(USAGE);
            return WRONG_USE;
        }
        Path folder;
        try {
            folder = Path.of(args[1]);
        } catch (InvalidPathException e) {
            errors.println(e.getMessage());
            return WRONG_USE;
        }
        try {
            AttendanceCli cli = new AttendanceCli(folder);
            if (isReport(args)) {
                cli.reportService().run(Integer.parseInt(args[2]), Integer.parseInt(args[3]));
            } else {
                cli.runSession(args[2]);
            }
            return OK;
        } catch (RuntimeException e) {
            errors.println(args[0] + " stopped: " + e);
            return FAILED;
        }
    }

    /** Only the form of the months is checked, because the RPG does not check them either (ATTRPT-R01). */
    private static boolean isReport(String[] args) {
        return args.length == 4 && args[0].equals("attrpt")
                && args[2].matches("[0-9]{6}") && args[3].matches("[0-9]{6}");
    }

    private static boolean isSession(String[] args) {
        return args.length == 3 && args[0].equals("session") && SESSION_PROGRAMS.contains(args[2]);
    }

    private AttendanceReportService reportService() {
        return new AttendanceReportService(people, dayCounter, files::writeReport);
    }

    private void runSession(String program) {
        SessionScreens screens = new SessionScreens(new SessionAnswers(folder.resolve("SESSION.tsv")));
        DayEntry dayEntry = new DayEntryService(people, days, unitOfWork, screens);
        DayInquiry dayInquiry = new DayInquiryService(people, dayCounter, screens);
        try {
            switch (program) {
                case "attent" -> dayEntry.run();
                case "attinq" -> dayInquiry.run();
                case "attmnu" -> new AttendanceMenuService(dayEntry, dayInquiry, reportService(), screens).run();
                default -> throw new IllegalArgumentException("Unknown program " + program);
            }
        } finally {
            // Also after a failure: days saved before it stay saved (ATTENT-R14).
            files.writeDays(days.all());
            screens.write(folder.resolve("SCREENS.tsv"));
        }
    }
}
