package com.workbench.attsnd.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The command line: from the files to QUEUE.txt, and the exit codes 0, 1, 2 and 3. */
public class AttendanceSenderCliTest {
    private static final String DAY = "ADEMPN,ADDATE,ADTYPE,ADREAS";
    private static final String SENT = "ASEMPN,ASDATE,ASTYPE,ASREAS,ASSTAT,ASCNT,ASLAST";
    private static final String OUT = "AOSEQ,AOEMPN,AODATE,AOCNT,AOTEXT,AOSENT";
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 5, 20, 0, 9);
    private static final String NEW_1001 = "<ProcessAttendance><ApplicationArea><Sender>ATTAPP</Sender>"
            + "<CreationDateTime>2026-12-31T20:00:05</CreationDateTime><BODID>0001001-20260414-00001</BODID>"
            + "</ApplicationArea><DataArea><Process/><Attendance><EmployeeID>0001001</EmployeeID>"
            + "<Date>2026-04-14</Date><Type>LEAVE</Type><Reason>R&amp;D</Reason></Attendance></DataArea>"
            + "</ProcessAttendance>";
    private static final String CANCEL_1003 = "<CancelAttendance><ApplicationArea><Sender>ATTAPP</Sender>"
            + "<CreationDateTime>2026-12-31T20:00:05</CreationDateTime><BODID>0001003-20260416-00002</BODID>"
            + "</ApplicationArea><DataArea><Cancel/><Attendance><EmployeeID>0001003</EmployeeID>"
            + "<Date>2026-04-16</Date><Type>WFH</Type><Reason></Reason></Attendance></DataArea></CancelAttendance>";

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();

    @Before
    public void sample() throws IOException {
        write("ATDAY.csv", DAY, "1002,20260415,h,Odd", "1001,20260414,L,R&D");
        write("ATSENT.csv", SENT, "1003,20260416,W,,S,1,12302026");
    }

    private Path file(String name) {
        return folder.getRoot().toPath().resolve(name);
    }

    private void write(String name, String... lines) throws IOException {
        Files.write(file(name), List.of(lines));
    }

    private List<String> lines(String name) throws IOException {
        return Files.readAllLines(file(name));
    }

    private int runPlain(String... args) {
        output.reset();
        errors.reset();
        return AttendanceSenderCli.run(args, () -> NOW, new PrintStream(output, true, StandardCharsets.UTF_8),
                new PrintStream(errors, true, StandardCharsets.UTF_8));
    }

    /** Runs with the folder in front of the arguments. */
    private int run(String... more) {
        List<String> args = new ArrayList<>(List.of(folder.getRoot().toString()));
        args.addAll(Arrays.asList(more));
        return runPlain(args.toArray(new String[0]));
    }

    private List<String> printed() {
        return output.toString(StandardCharsets.UTF_8).lines().toList();
    }

    private String errorText() {
        return errors.toString(StandardCharsets.UTF_8);
    }

    /** Exit code 0: all four files and the job message. The second run finds nothing to send. */
    @Test
    public void fromTheFilesToTheQueue() throws IOException {
        List<String> days = lines("ATDAY.csv");
        assertEquals(0, run("--date", "20261231", "--time", "200005"));
        assertEquals("", errorText());
        assertEquals(List.of("Messages sent to HR: 00002",
                "Not sent, the type is not L or W: employee 1002, date 20260415"), printed());
        assertEquals(List.of(NEW_1001, CANCEL_1003), lines("QUEUE.txt"));
        List<String> sent = List.of(SENT, "1001,20260414,L,R&D,S,1,20261231", "1003,20260416,W,,X,2,20261231");
        assertEquals(sent, lines("ATSENT.csv"));
        assertEquals(List.of(OUT, "1,1001,20260414,1," + NEW_1001 + ",20261231200005",
                "2,1003,20260416,2," + CANCEL_1003 + ",20261231200005"), lines("ATOUT.csv"));
        assertEquals(days, lines("ATDAY.csv"));

        assertEquals(0, run("--date", "20270104", "--time", "200000"));
        assertEquals("Messages sent to HR: 00000", printed().get(0));
        assertEquals(2, lines("QUEUE.txt").size());
        assertEquals(sent, lines("ATSENT.csv"));
    }

    /** ATTSND-R14, R15: without options the clock gives both; with only a job date the messages have the real moment. */
    @Test
    public void whatIsLeftOutComesFromTheClock() throws IOException {
        assertEquals(0, run());
        assertTrue(lines("QUEUE.txt").get(0).contains("<CreationDateTime>2027-01-05T20:00:09<"));
        assertEquals("1003,20260416,W,,X,2,20270105", lines("ATSENT.csv").get(2));
        sample();
        assertEquals(0, run("--date", "20261231"));
        assertTrue(lines("QUEUE.txt").get(2).contains("<CreationDateTime>2027-01-05T20:00:09<"));
        assertEquals("1003,20260416,W,,X,2,20261231", lines("ATSENT.csv").get(2));
    }

    /**
     * ATTSND-R21, R22 and R24, exit code 1: the queue cannot be written. There is no count, the message is noted, and
     * the next run sends it first and unchanged.
     */
    @Test
    public void aRunThatBreaksOffIsExitCode1AndTheNextOneGoesOn() throws IOException {
        Files.createDirectory(file("QUEUE.txt"));
        assertEquals(1, run("--date", "20261231", "--time", "200005"));
        assertEquals(List.of(), printed());
        assertTrue(errorText(), errorText().startsWith("The run stopped: "));
        assertEquals(List.of(SENT, "1001,20260414,L,R&D,S,1,20261231", "1003,20260416,W,,S,1,12302026"),
                lines("ATSENT.csv"));
        assertEquals(List.of(OUT, "1,1001,20260414,1," + NEW_1001 + ",0"), lines("ATOUT.csv"));
        Files.delete(file("QUEUE.txt"));
        write("ATDAY.csv", DAY);
        assertEquals(0, run("--date", "20270104", "--time", "200006"));
        assertEquals(List.of("Messages sent to HR: 00003"), printed());
        List<String> queue = lines("QUEUE.txt");
        assertEquals(NEW_1001, queue.get(0));
        assertTrue(queue.get(1), queue.get(1).startsWith("<CancelAttendance>") && queue.get(1)
                .contains("<CreationDateTime>2027-01-04T20:00:06</CreationDateTime><BODID>0001001-20260414-00002<"));
        assertTrue(queue.get(2), queue.get(2).contains("<BODID>0001003-20260416-00002<"));
    }

    /** Exit code 1. Without ATSENT HR would get every day again, without ATDAY a cancellation of every day. */
    @Test
    public void aMissingTableIsExitCode1AndNothingIsSent() throws IOException {
        for (String table : List.of("ATDAY.csv", "ATSENT.csv")) {
            sample();
            Files.delete(file(table));
            assertEquals(table, 1, run());
            assertEquals(List.of(), printed());
            assertFalse(Files.exists(file("QUEUE.txt")));
        }
        assertEquals(1, runPlain(file("no such folder").toString()));
    }

    /** Exit code 1: the wrong line is named, nothing is sent and the tables stay as they are. */
    @Test
    public void aWrongRowIsExitCode1AndNothingIsSent() throws IOException {
        for (String row : List.of("1004,20260417,L", "1004,20260417,L,a,b", "x,20260417,L,", "1004,20260417,LL,",
                "12345678,20260417,L,", "1001,20260414,L,twice")) {
            write("ATDAY.csv", DAY, "1001,20260414,L,", row);
            assertEquals(row, 1, run());
            assertTrue(errorText(), errorText().contains("ATDAY.csv line 3"));
        }
        write("ATDAY.csv", "ADEMPN,ADDATE,ADREAS,ADTYPE");
        assertEquals(1, run());
        assertFalse(Files.exists(file("QUEUE.txt")));
        assertEquals(List.of(SENT, "1003,20260416,W,,S,1,12302026"), lines("ATSENT.csv"));
    }

    /** Exit code 2: 29 February 2026 and 24:00:00 do not exist. */
    @Test
    public void wrongArgumentsAreExitCode2() throws IOException {
        for (String[] wrong : new String[][] {{"--date", "20260229"}, {"--date", "2026-12-31"}, {"--date"},
                {"--time", "240000"}, {"--time", "2000"}, {"--when", "1"}, {"second folder"}}) {
            assertEquals(String.join(" ", wrong), 2, run(wrong));
            assertTrue(errorText(), errorText().contains("Usage: AttendanceSenderCli <folder>"));
            assertEquals(List.of(), printed());
        }
        assertEquals(2, runPlain());
        assertFalse(Files.exists(file("QUEUE.txt")));
    }

    /** ATTSND-R23, exit code 3: another run in the same process holds the folder. */
    @Test
    public void aSecondRunIsExitCode3AndNothingIsSent() throws IOException {
        try (FileChannel other = lockFile()) {
            other.lock();
            assertEquals(3, run());
            assertEquals(List.of("Another run is active: nothing was sent to HR"), printed());
            assertFalse(Files.exists(file("QUEUE.txt")));
            assertEquals(List.of(SENT, "1003,20260416,W,,S,1,12302026"), lines("ATSENT.csv"));
        }
        assertEquals("the lock is gone", 0, run());
    }

    /** ATTSND-R23: a second run as a process of its own, as a second job would be. */
    @Test
    public void aSecondProcessIsExitCode3() throws IOException, InterruptedException {
        try (FileChannel other = lockFile()) {
            other.lock();
            assertEquals(3, runAsProcess());
        }
        assertFalse(Files.exists(file("QUEUE.txt")));
        assertEquals(0, runAsProcess());
        assertEquals(2, lines("QUEUE.txt").size());
    }

    private FileChannel lockFile() throws IOException {
        return FileChannel.open(file("RUN.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
    }

    private int runAsProcess() throws IOException, InterruptedException {
        Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp",
                Path.of(AttendanceSenderCli.class.getProtectionDomain().getCodeSource().getLocation().getPath())
                        .toString(), AttendanceSenderCli.class.getName(), folder.getRoot().toString())
                .redirectErrorStream(true).redirectOutput(file("process.txt").toFile()).start();
        assertTrue("the process must end", process.waitFor(60, TimeUnit.SECONDS));
        return process.exitValue();
    }
}
