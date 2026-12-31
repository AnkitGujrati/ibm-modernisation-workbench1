package com.workbench.attsnd;

import com.workbench.attsnd.support.FlowCases;
import com.workbench.attsnd.support.MemoryStore;
import org.junit.Test;

/** The whole set in memory; H2SenderTest runs the same on a database. */
public class AttendanceSenderFlowTest {
    @Test
    public void fromTheTablesToTheQueue() {
        FlowCases.fromTheTablesToTheQueue(new MemoryStore());
    }

    @Test
    public void aRunThatStopsHalfwayLeavesNothingHalfDone() {
        FlowCases.stoppedHalfway(new MemoryStore());
    }
}
