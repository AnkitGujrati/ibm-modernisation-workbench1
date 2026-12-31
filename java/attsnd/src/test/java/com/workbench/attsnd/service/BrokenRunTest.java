package com.workbench.attsnd.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.queue.MessageQueueException;
import com.workbench.attsnd.support.BrokenRunCases;
import com.workbench.attsnd.support.BrokenRunCases.Start;
import com.workbench.attsnd.support.HrMessageReader;
import com.workbench.attsnd.support.Job;
import com.workbench.attsnd.support.MemoryStore;
import java.util.List;
import org.junit.Test;

/** ATTSND-R21 (b) and ATTSND-R22: a run that breaks off, and the run after it. */
public class BrokenRunTest {

    /** 7 stops and 4 things that happen in between. */
    @Test
    public void aNewDay() {
        assertEquals(28, BrokenRunCases.oneStop(Start.NEW, MemoryStore::new));
    }

    /** 7 stops and 5 things that happen in between; one is that the change is changed back. */
    @Test
    public void aChangedDay() {
        assertEquals(35, BrokenRunCases.oneStop(Start.CHANGED, MemoryStore::new));
    }

    /** 7 stops and 3 things that happen in between. */
    @Test
    public void aCancelledDay() {
        assertEquals(21, BrokenRunCases.oneStop(Start.CANCELLED, MemoryStore::new));
    }

    /** 7 stops and 4 things that happen in between. */
    @Test
    public void aCancelledDayThatWasEnteredAgain() {
        assertEquals(28, BrokenRunCases.oneStop(Start.ENTERED_AGAIN, MemoryStore::new));
    }

    /** 3 stops, 4 stops of the run that sends the message again, before or after the 4, 5, 3 and 4 things: 24 x 16. */
    @Test
    public void aSecondStopWhileTheMessageIsSentAgain() {
        int cases = 0;
        for (Start start : Start.values()) {
            cases += BrokenRunCases.stopWhileResending(start, MemoryStore::new);
        }
        assertEquals(24 * 16, cases);
    }

    /** The example of question R21: leave is sent, the job breaks off, the leave is deleted. HR gets a cancellation. */
    @Test
    public void leaveThatIsDeletedAfterABreakIsCancelled() {
        Job job = new Job(new MemoryStore()).day(1001, 20260414, "L", "");
        job.afterSending = text -> {
            throw new IllegalStateException("the job breaks off");
        };
        assertThrows(IllegalStateException.class, job::run);
        job.afterSending = text -> { };
        job.store.delete(1001, 20260414);
        job.evening(2027, 1, 1);
        assertEquals("the message of the broken run counts in this run", 2, job.run().messagesSent());
        assertEquals("exactly the same text, with its first creation time", job.queue.get(0), job.queue.get(1));
        assertEquals("2026-12-31T20:00:05", HrMessageReader.read(job.queue.get(1)).created());
        assertEquals("Cancel 0001001-20260414-00002 LEAVE ", HrMessageReader.read(job.queue.get(2)).brief());
        assertEquals("2027-01-01T20:00:05", HrMessageReader.read(job.queue.get(2)).created());
        assertEquals(List.of(new SentDay(1001, 20260414, "L", "", "X", 2, 20270101)), job.store.allSentDays());
    }

    /** ATTSND-R21: the ATSENT row and the message are there before it is on the queue, and marked only after that. */
    @Test
    public void theMessageIsNotedBeforeItIsSentAndMarkedAfterwards() {
        Job job = new Job(new MemoryStore()).day(1001, 20260414, "L", "").sent(1002, 20260414, "L", "", "S", 1, 0);
        job.afterSending = text -> {
            List<OutboxMessage> all = job.store.allMessages();
            assertEquals(job.queue.size(), all.size());
            OutboxMessage last = all.get(all.size() - 1);
            assertEquals(text, last.text());
            assertEquals(0, last.sentAt());
            SentDay row = job.store.allSentDays().get(all.size() - 1);
            assertEquals(all.size() == 1 ? "S" : "X", row.status());
            assertEquals(last.messageCount(), row.messageCount());
        };
        job.run();
        assertEquals(List.of(new OutboxMessage(1, 1001, 20260414, 1, job.queue.get(0), 20261231200005L),
                new OutboxMessage(2, 1002, 20260414, 2, job.queue.get(1), 20261231200005L)), job.store.allMessages());
    }

    /**
     * ATTSND-R22: the queue is full at 1002. 1001 is sent and noted; 1003 and the cancellation of 1000 are not, and
     * there is no count. The next evening the message of 1002 comes first, then the rest.
     */
    @Test
    public void afterAnErrorTheNextRunSendsWhatIsLeft() {
        Job job = new Job(new MemoryStore()).sent(1000, 20260414, "L", "", "S", 1, 12302026)
                .day(1001, 20260414, "L", "").day(1002, 20260414, "L", "").day(1003, 20260414, "L", "");
        assertThrows(MessageQueueException.class, () -> job.tryRun(job.store, text -> {
            if (text.contains("0001002-")) {
                throw new MessageQueueException("queue full", null);
            }
            job.queue.add(text);
        }));
        assertEquals(List.of("Process 0001001-20260414-00001 LEAVE "), HrMessageReader.brief(job.queue));
        assertEquals(List.of(new SentDay(1000, 20260414, "L", "", "S", 1, 12302026),
                new SentDay(1001, 20260414, "L", "", "S", 1, 20261231),
                new SentDay(1002, 20260414, "L", "", "S", 1, 20261231)), job.store.allSentDays());
        job.evening(2027, 1, 1);
        assertEquals(List.of("Process 0001002-20260414-00001 LEAVE ", "Process 0001003-20260414-00001 LEAVE ",
                "Cancel 0001000-20260414-00002 LEAVE "), job.runAndRead());
    }

    /** ATTSND-R21: several messages left behind go out in the order in which they were noted, not by employee. */
    @Test
    public void messagesLeftBehindKeepTheirOrder() {
        Job job = new Job(new MemoryStore());
        job.store.outbox().add(new SentDay(1009, 20260414, "L", "", "S", 1, 0), "<first/>");
        job.store.outbox().add(new SentDay(1001, 20260414, "L", "", "S", 1, 0), "<second/>");
        job.store.outbox().add(new SentDay(1005, 20260414, "L", "", "S", 1, 0), "<third/>");
        assertEquals(3, job.run().messagesSent());
        assertEquals(List.of("<first/>", "<second/>", "<third/>"), job.queue);
    }
}
