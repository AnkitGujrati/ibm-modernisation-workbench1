package com.workbench.attsnd.queue;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * A data queue on IBM i, reached through the SQL procedure QSYS2.SEND_DATA_QUEUE.
 *
 * <p><b>THIS CLASS HAS NEVER RUN ON AN IBM i.</b> The IBM documentation, which has a page for release 7.4, describes
 * the procedure as similar to QSNDDTAQ, with the three parameters used below. The optional KEY_DATA and ASYNCHRONOUS
 * are left out. Before use, check on the real system:
 * <ul>
 * <li>that the installed release has the procedure;
 * <li>that the library may be *LIBL, as in the RPG. The documentation confirms this for QSNDDTAQ and for
 *     RECEIVE_DATA_QUEUE, but it was not confirmed for this procedure. If it may, the library list of the connection
 *     must contain ATTDTA; if not, name the library;
 * <li>that the bytes on the queue are the same as those of the RPG. The procedure converts the text to the character
 *     set (CCSID) of the job, here the database job, which can differ from that of the RPG job. The variants with
 *     _BINARY and _UTF8 in their name are not used.
 * </ul>
 */
public class IbmiDataQueue implements MessageQueue {
    /** ATTSND-R20: the queue of the RPG, and the library list in which it is looked up. */
    public static final String HR_QUEUE = "ATHRQ";
    public static final String LIBRARY_LIST = "*LIBL";

    private static final String SEND =
            "CALL QSYS2.SEND_DATA_QUEUE(MESSAGE_DATA => ?, DATA_QUEUE => ?, DATA_QUEUE_LIBRARY => ?)";

    private final Connection connection;
    private final String library;
    private final String queue;

    /**
     * @param library name of the library in capitals, or {@link #LIBRARY_LIST}
     * @param queue name of the queue in capitals, normally {@link #HR_QUEUE}
     */
    public IbmiDataQueue(Connection connection, String library, String queue) {
        this.connection = connection;
        this.library = library;
        this.queue = queue;
    }

    @Override
    public void send(String text) {
        try (CallableStatement statement = connection.prepareCall(SEND)) {
            statement.setString(1, text);
            statement.setString(2, queue);
            statement.setString(3, library);
            statement.execute();
        } catch (SQLException e) {
            throw new MessageQueueException("The message could not be put on queue " + library + "/" + queue, e);
        }
    }
}
