package com.workbench.attsnd.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.support.Job;
import com.workbench.attsnd.support.MemoryStore;
import java.util.List;
import org.junit.Test;

/** The tables in memory behave like a database where the other tests depend on it. */
public class MemoryTablesTest {
    private static final SentDay FIRST = new SentDay(1, 20260401, "L", "", "S", 1, 0);

    private final MemoryStore store = new MemoryStore();

    /** ATTSND-R21: a new row, a changed row and a message are undone together. */
    @Test
    public void failedWorkIsUndoneAsAWhole() {
        store.add(FIRST);
        assertThrows(ArithmeticException.class, () -> store.unitOfWork().execute(() -> {
            store.sentDays().insert(new SentDay(2, 20260401, "L", "", "S", 1, 0));
            store.sentDays().update(new SentDay(1, 20260401, "W", "", "X", 2, 0));
            store.outbox().add(FIRST, "<a/>");
            throw new ArithmeticException("stop");
        }));
        assertEquals(List.of(FIRST), store.allSentDays());
        assertEquals(List.of(), store.allMessages());
        assertEquals("the number is free again", 1, store.outbox().add(FIRST, "<a/>").sequence());
    }

    /** Both keys are unique: UNIQUE in ATSENT.pf. */
    @Test
    public void aRowCannotBeAddedTwiceOrChangedWhenMissing() {
        store.add(FIRST);
        assertThrows(RepositoryException.class, () -> store.sentDays().insert(FIRST));
        assertThrows(RepositoryException.class,
                () -> store.sentDays().update(new SentDay(2, 20260401, "L", "", "S", 1, 0)));
    }

    @Test
    public void aMessageIsMarkedOnce() {
        Job job = new Job(store).day(1, 20260401, "L", "");
        job.run();
        assertThrows(RepositoryException.class,
                () -> store.outbox().markSent(store.allMessages().get(0), job.now));
    }
}
