package com.workbench.attsnd.queue;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.attsnd.support.FakeDatabase;
import java.sql.SQLException;
import java.util.List;
import org.junit.Test;

/** ATTSND-R20, L7, L8 and L110: one call for each message, to ATHRQ in *LIBL. The real procedure was never called. */
public class IbmiDataQueueTest {
    private final FakeDatabase db = new FakeDatabase();
    private final MessageQueue queue =
            new IbmiDataQueue(db.connection, IbmiDataQueue.LIBRARY_LIST, IbmiDataQueue.HR_QUEUE);

    @Test
    public void theTextGoesToTheQueueOfTheRpg() {
        queue.send("<ProcessAttendance/>");
        assertEquals(List.of("CALL QSYS2.SEND_DATA_QUEUE(MESSAGE_DATA => ?, DATA_QUEUE => ?, DATA_QUEUE_LIBRARY => ?)"),
                db.calls);
        assertEquals(List.of("<ProcessAttendance/>", "ATHRQ", "*LIBL"), db.values);
    }

    /** ATTSND-R22: the run must stop. */
    @Test
    public void aMessageThatIsRefusedIsAnError() {
        db.error = new SQLException("CPF9801", "38501");
        assertThrows(MessageQueueException.class, () -> queue.send("<ProcessAttendance/>"));
    }
}
