package com.workbench.attsnd.cli;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.repository.RunGuard;
import com.workbench.attsnd.repository.memory.InMemoryAttendanceDayRepository;
import com.workbench.attsnd.repository.memory.InMemoryOutboxRepository;
import com.workbench.attsnd.repository.memory.InMemorySentDayRepository;
import com.workbench.attsnd.repository.memory.InMemoryUnitOfWork;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The tables as CSV files in one folder, for one run at a time (ATTSND-R23). The files are read after the folder is
 * locked and written back before the lock is given up, so that the next run sees everything this one did.
 *
 * <p>In between, the tables are in memory only. If the process is killed, QUEUE.txt can have messages that ATSENT.csv
 * and ATOUT.csv do not know. Only a database gives the safety of ATTSND-R21.
 */
class TableFolder implements RunGuard {
    private final Path folder;
    private final CsvFile dayFile;
    private final CsvFile sentDayFile;
    private final Path outboxPath;
    private final CsvFile outboxFile;

    private final InMemoryUnitOfWork unitOfWork = new InMemoryUnitOfWork();
    private final InMemoryAttendanceDayRepository days = new InMemoryAttendanceDayRepository(unitOfWork);
    private final InMemorySentDayRepository sentDays = new InMemorySentDayRepository(unitOfWork);
    private final InMemoryOutboxRepository outbox = new InMemoryOutboxRepository(unitOfWork);

    TableFolder(Path folder) {
        this.folder = folder;
        dayFile = new CsvFile(folder.resolve("ATDAY.csv"), "ADEMPN,ADDATE,ADTYPE,ADREAS");
        sentDayFile = new CsvFile(folder.resolve("ATSENT.csv"), "ASEMPN,ASDATE,ASTYPE,ASREAS,ASSTAT,ASCNT,ASLAST");
        outboxPath = folder.resolve("ATOUT.csv");
        outboxFile = new CsvFile(outboxPath, "AOSEQ,AOEMPN,AODATE,AOCNT,AOTEXT,AOSENT");
    }

    InMemoryUnitOfWork unitOfWork() {
        return unitOfWork;
    }

    InMemoryAttendanceDayRepository days() {
        return days;
    }

    InMemorySentDayRepository sentDays() {
        return sentDays;
    }

    InMemoryOutboxRepository outbox() {
        return outbox;
    }

    /** Can be used once. The operating system gives up the lock when the process ends in any way. */
    @Override
    public <T> Optional<T> runAlone(Supplier<T> run) {
        // The lock file stays behind: deleting it could take away the lock of the next run.
        try (FileChannel lockFile = FileChannel.open(folder.resolve("RUN.lock"), StandardOpenOption.CREATE,
                StandardOpenOption.WRITE)) {
            if (!lock(lockFile)) {
                return Optional.empty();
            }
            readTables();
            try {
                return Optional.of(run.get());
            } finally {
                // Also after an error: what was noted and sent before it stays (ATTSND-R22).
                writeTables();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot lock folder " + folder, e);
        }
    }

    private static boolean lock(FileChannel lockFile) throws IOException {
        try {
            return lockFile.tryLock() != null;
        } catch (OverlappingFileLockException e) {
            return false; // another run in this same process
        }
    }

    /**
     * Only ATOUT may be missing, because the RPG does not have it. Without ATSENT HR would get every day again as new,
     * and without ATDAY a cancellation for every day.
     */
    private void readTables() {
        dayFile.read(v -> days.add(new AttendanceDay(number(v.get(0)), number(v.get(1)), v.get(2), v.get(3))));
        sentDayFile.read(v -> sentDays.insert(new SentDay(number(v.get(0)), number(v.get(1)), v.get(2), v.get(3),
                v.get(4), number(v.get(5)), number(v.get(6)))));
        if (Files.exists(outboxPath)) {
            outboxFile.read(v -> outbox.restore(new OutboxMessage(Long.parseLong(v.get(0)), number(v.get(1)),
                    number(v.get(2)), number(v.get(3)), v.get(4), Long.parseLong(v.get(5)))));
        }
    }

    private void writeTables() {
        sentDayFile.write(sentDays.all(), r -> List.of(r.employeeNumber(), r.date(), r.type(), r.reason(),
                r.status(), r.messageCount(), r.lastSent()));
        outboxFile.write(outbox.all(), r -> List.of(r.sequence(), r.employeeNumber(), r.date(), r.messageCount(),
                r.text(), r.sentAt()));
    }

    private static int number(String text) {
        return Integer.parseInt(text);
    }
}
