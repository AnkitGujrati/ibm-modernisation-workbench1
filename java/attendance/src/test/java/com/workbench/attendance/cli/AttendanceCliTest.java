package com.workbench.attendance.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The command line on CSV files, with the same expected values from the RPG source as the service tests. */
public class AttendanceCliTest {
    private static final String DAYS = "ADEMPN,ADDATE,ADTYPE,ADREAS";

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private String errors;

    @Before
    public void fillTables() throws IOException {
        file("ATEMP.csv", "AEEMPN,AENAME,AEDEPT", "2,Ben,IT", "1,Anna,HR");
        file("ATDAY.csv", DAYS, "2,20260501,W,", "1,20260401,L,OLD", "1,20260402,W,OLD");
    }

    private Path path(String name) {
        return folder.getRoot().toPath().resolve(name);
    }

    private void file(String name, String... lines) throws IOException {
        Files.write(path(name), List.of(lines));
    }

    private List<String> file(String name) throws IOException {
        return Files.readAllLines(path(name));
    }

    /** Runs a step; the folder goes after the name of the step. */
    private int run(String step, String... parameters) {
        List<String> args = new ArrayList<>(List.of(step, folder.getRoot().toString()));
        args.addAll(List.of(parameters));
        return run(args.toArray(new String[0]));
    }

    private int run(String[] args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int code = AttendanceCli.run(args, new PrintStream(out, true, StandardCharsets.UTF_8));
        errors = out.toString(StandardCharsets.UTF_8);
        return code;
    }

    /** ATTCNT-R01 to R06 through the step attcnt: the parameters after the call. */
    @Test
    public void attcntWritesTheCounts() throws IOException {
        assertEquals(0, run("attcnt", "1", "202604", "202612"));
        assertEquals(List.of("PEMP,PFROM,PTO,PLEAV,PWFH", "1,202604,202612,1,1"), file("COUNT.csv"));
    }

    /**
     * ATTRPT-R01 to R05. R06 and R07 are NOT COMPLETE: there are no pages, so the heading comes once and the totals
     * follow the last person.
     */
    @Test
    public void attrptWritesTheReportLinesInPrintOrder() throws IOException {
        List<String> before = file("ATDAY.csv");
        assertEquals(0, run("attrpt", "202604", "202612"));
        assertEquals(List.of("FORMAT,FROM,TO,NUMBER,NAME,DEPT,PEOPLE,LEAVE,WFH",
                "ATHDR,202604,202612,,,,,,",
                "ATPER,,,1,Anna,HR,,1,1",
                "ATMON,202604,202604,,,,,1,1",
                "ATPER,,,2,Ben,IT,,0,1",
                "ATMON,202605,202605,,,,,0,1",
                "ATTOT,,,,,,2,1,2"), file("REPORT.csv"));
        assertEquals(before, file("ATDAY.csv"));
    }

    /**
     * The session step from the menu. Entry: 1 to 7 April, W for Anna = 5 days; the type is cleared and must be typed
     * again; then *CLEAR empties the reason. ATTMNU-R01: Enter with nothing typed is option 0.
     */
    @Test
    public void aSessionReplaysTheWholeMenu() throws IOException {
        file("SESSION.tsv", "MENU\tENTER\t1",
                "ENTRY\tENTER\t1\t20260401\t20260407\tw\ttrip",
                "ENTRY\tENTER\t2",
                "ENTRY\tENTER\t\t20260501\t20260501\tL\t*CLEAR",
                "ENTRY\tF3",
                "MENU\tENTER\t2",
                "PEOPLE\tENTER\t202604\t202605\t1=5;2=5",
                "MONTHS\tF12",
                "MONTHS\tENTER",
                "PEOPLE\tF12",
                "PEOPLE\tF3",
                "MENU\tENTER\t3",
                "MENU\tENTER",
                "MENU\tF3");
        assertEquals(errors, 0, run("session", "attmnu"));
        assertEquals(List.of("MENU\t0\t",
                "ENTRY\t0\t\t0\t0\t\t\t",
                "ENTRY\t1\tAnna\t20260401\t20260407\t\tTRIP\t5 days saved",
                "ENTRY\t2\tBen\t20260401\t20260407\t\tTRIP\tType must be L, W or D",
                "ENTRY\t2\tBen\t20260501\t20260501\t\t\t1 days saved",
                "MENU\t0\t",
                "PERSON\t1\tAnna\tHR\t0\t5", "PERSON\t2\tBen\tIT\t1\t0", "PEOPLE\t202604\t202612\t1\t5\t",
                "MONTH\t202604\t0\t5", "MONTH\t202605\t0\t0", "MONTHS\t1\tAnna",
                "MONTH\t202604\t0\t0", "MONTH\t202605\t1\t0", "MONTHS\t2\tBen",
                "PERSON\t1\tAnna\tHR\t0\t5", "PERSON\t2\tBen\tIT\t1\t0", "PEOPLE\t202604\t202605\t1\t5\t",
                "PERSON\t1\tAnna\tHR\t0\t5", "PERSON\t2\tBen\tIT\t1\t0", "PEOPLE\t202604\t202605\t1\t5\t",
                "MENU\t0\t",
                "ATHDR\t202604\t202612",
                "ATPER\t1\tAnna\tHR\t0\t5", "ATMON\t202604\t0\t5",
                "ATPER\t2\tBen\tIT\t1\t0", "ATMON\t202605\t1\t0",
                "ATTOT\t2\t1\t5",
                "MENU\t0\tReport printed",
                "MENU\t0\tChoose an option from the list"), file("SCREENS.tsv"));
        assertEquals(List.of(DAYS, "1,20260401,W,TRIP", "1,20260402,W,TRIP", "1,20260403,W,TRIP", "1,20260406,W,TRIP",
                "1,20260407,W,TRIP", "2,20260501,L,"), file("ATDAY.csv"));
    }

    /** ATTENT-R15, changed: 2 April is held by another job, so the change of 1 April is undone. */
    @Test
    public void aLockedDayInASessionSavesNothing() throws IOException {
        file("LOCKED.csv", "ADEMPN,ADDATE", "1,20260402");
        file("SESSION.tsv", "ENTRY\tENTER\t1\t20260401\t20260403\tL\tNEW", "ENTRY\tENTER\t\t\t20260401");
        assertEquals(errors, 0, run("session", "attent"));
        assertEquals(List.of("ENTRY\t0\t\t0\t0\t\t\t",
                "ENTRY\t1\tAnna\t20260401\t20260403\tL\tNEW\tNothing saved, days in use. Try again",
                // The fields stayed, also the type; with one day less the entry succeeds.
                "ENTRY\t1\tAnna\t20260401\t20260401\t\tNEW\t1 days saved"), file("SCREENS.tsv"));
        assertEquals(List.of(DAYS, "1,20260401,L,NEW", "1,20260402,W,OLD", "2,20260501,W,"), file("ATDAY.csv"));
    }

    /** ATTENT-R06, ATTINQ-R02, changed: the period setting on the command line, over a year end. */
    @Test
    public void aSessionTakesThePeriodSetting() throws IOException {
        file("SESSION.tsv", "ENTRY\tENTER\t1\t20261231\t20270104\tL", "ENTRY\tENTER\t\t20261031\t\tL");
        assertEquals(errors, 0, run("session", "attent", "202611", "202702"));
        // Thursday 31, Friday 1 and Monday 4: 3 days.
        assertEquals(List.of("ENTRY\t0\t\t0\t0\t\t\t",
                "ENTRY\t1\tAnna\t20261231\t20270104\t\t\t3 days saved",
                "ENTRY\t1\tAnna\t20261031\t20270104\tL\t\tDates must be from 20261101 to 20270228"),
                file("SCREENS.tsv"));
        file("SESSION.tsv", "PEOPLE\tENTER\t202612\t202701\t1=5");
        assertEquals(errors, 0, run("session", "attinq", "202611", "202702"));
        assertEquals(List.of("PERSON\t1\tAnna\tHR\t3\t0", "PERSON\t2\tBen\tIT\t0\t0", "PEOPLE\t202611\t202702\t3\t0\t",
                "MONTH\t202612\t1\t0", "MONTH\t202701\t2\t0", "MONTHS\t1\tAnna"), file("SCREENS.tsv"));
    }

    /** A script for the wrong screen stops the step with code 1; the entry saved before that stays. */
    @Test
    public void aSessionThatStopsKeepsWhatWasSavedBefore() throws IOException {
        file("SESSION.tsv", "ENTRY\tENTER\t2\t20260401\t20260401\tL", "MENU\tENTER\t1");
        assertEquals(1, run("session", "attent"));
        assertTrue(errors, errors.contains("SESSION.tsv line 2"));
        assertEquals(List.of(DAYS, "1,20260401,L,OLD", "1,20260402,W,OLD", "2,20260401,L,", "2,20260501,W,"),
                file("ATDAY.csv"));
        assertEquals("ENTRY\t2\tBen\t20260401\t20260401\t\t\t1 days saved", file("SCREENS.tsv").get(1));
    }

    /** What a 5250 screen cannot send is refused: F12 where it is not defined, too many fields, unknown keys. */
    @Test
    public void actionsThatTheScreenDoesNotHaveAreRefused() throws IOException {
        List<String> before = file("ATDAY.csv");
        for (String action : List.of("ENTRY\tF12", "ENTRY\tENTER\t1\t2\t3\tL\tR\tX", "ENTRY\tF5", "ENTRY",
                "ENTRY\tENTER\tone", "ENTRY\tENTER\t1\t20260401\t20260401\tL\ta,b",
                "ENTRY\tENTER\t10000000", "ENTRY\tENTER\t1\t20260401\t20260401\tLW")) {
            file("SESSION.tsv", action);
            assertEquals(action, 1, run("session", "attent"));
            assertEquals(action, List.of(before.get(0), before.get(2), before.get(3), before.get(1)),
                    sortedOrUnchanged(before));
        }
        for (String options : List.of("9=5", "1", "1=5=5")) {
            file("SESSION.tsv", "PEOPLE\tENTER\t\t\t" + options);
            assertEquals(options, 1, run("session", "attinq"));
        }
    }

    /** ATDAY.csv is written back sorted by key, unless the script could not even be read. */
    private List<String> sortedOrUnchanged(List<String> before) throws IOException {
        List<String> now = file("ATDAY.csv");
        return now.equals(before) ? List.of(before.get(0), before.get(2), before.get(3), before.get(1)) : now;
    }

    @Test
    public void wrongArgumentsGiveExitCodeTwo() {
        assertEquals(2, run(new String[0]));
        assertEquals(2, run("nothing"));
        assertEquals(2, run("attcnt", "1", "202604"));
        assertEquals(2, run("attrpt", "april", "202612"));
        assertEquals(2, run("session", "attcnt"));
        assertEquals(2, run("session", "attent", "202611"));
        assertEquals(2, run("session", "attent", "202604", "202613"));
        assertEquals(2, run("session", "attent", "202701", "202612"));
        assertFalse(Files.exists(path("SCREENS.tsv")));
    }

    /** ATTCNT and ATTRPT take months of 6 digits; a longer one stops the step. */
    @Test
    public void aParameterThatDoesNotFitStopsTheStep() {
        assertEquals(1, run("attcnt", "1", "202604", "1000000"));
        assertEquals(1, run("attrpt", "202604", "1000000"));
        assertFalse(Files.exists(path("REPORT.csv")));
    }
}
