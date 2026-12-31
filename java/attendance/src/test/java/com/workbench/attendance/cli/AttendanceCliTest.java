package com.workbench.attendance.cli;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The command line and its files. */
public class AttendanceCliTest {
    private static final String DAYS = "ADEMPN,ADDATE,ADTYPE,ADREAS";

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Before
    public void tables() throws IOException {
        file("ATEMP.csv", "AEEMPN,AENAME,AEDEPT", "1003,Chen Li,HR", "1001,Asha Rao,FIN");
        file("ATDAY.csv", DAYS, "1001,20260430,L,Family", "1001,20260601,W,Home", "1003,20260502,X,");
    }

    private void file(String name, String... lines) throws IOException {
        Files.write(folder.getRoot().toPath().resolve(name), List.of(lines));
    }

    private List<String> file(String name) throws IOException {
        return Files.readAllLines(folder.getRoot().toPath().resolve(name));
    }

    private int run(String command, String... more) {
        String[] args = new String[more.length + 2];
        args[0] = command;
        args[1] = folder.getRoot().toString();
        System.arraycopy(more, 0, args, 2, more.length);
        return AttendanceCli.run(args, new PrintStream(OutputStream.nullOutputStream()));
    }

    @Test
    public void theReportHasOneRowPerPrintedFormat() throws IOException {
        assertEquals(0, run("attrpt", "202604", "202612"));
        assertEquals(List.of("FORMAT,FROM,TO,NUMBER,NAME,DEPT,PEOPLE,LEAVE,WFH",
                "ATHDR,202604,202612,,,,,,",
                "ATPER,,,1001,Asha Rao,FIN,,1,1",
                "ATMON,202604,202604,,,,,1,0",
                "ATMON,202606,202606,,,,,0,1",
                "ATPER,,,1003,Chen Li,HR,,0,0",
                "ATTOT,,,,,,2,1,1"), file("REPORT.csv"));
    }

    /** Thursday 30 April to Monday 4 May: three working days, one of them replaced. */
    @Test
    public void anEntryIsSavedInCapitalsAndAReasonMayHaveAComma() throws IOException {
        file("SESSION.tsv", "ENTRY\tENTER\t1001\t20260430\t20260504\tw\tSick, \"home\"");
        assertEquals(0, run("session", "attent"));
        assertEquals(List.of("ENTRY\t\t\t\t\t\t\t",
                "ENTRY\t1001\tAsha Rao\t20260430\t20260504\tW\tSICK, \"HOME\"\t3 days saved"), file("SCREENS.tsv"));
        String reason = ",W,\"SICK, \"\"HOME\"\"\"";
        assertEquals(List.of(DAYS, "1001,20260430" + reason, "1001,20260501" + reason, "1001,20260504" + reason,
                "1001,20260601,W,Home", "1003,20260502,X,"), file("ATDAY.csv"));
        assertEquals("the file can be read again", 0, run("attrpt", "202604", "202612"));
    }

    @Test
    public void aSessionGoesThroughMenuListAndMonths() throws IOException {
        file("SESSION.tsv", "MENU\tENTER\t2", "PEOPLE\tENTER\t202606\t\t1003=5;1001=5", "MONTHS\tF12",
                "MONTHS\tF3", "MENU\tENTER\t3", "MENU\tENTER\t9");
        assertEquals(0, run("session", "attmnu"));
        List<String> shown = file("SCREENS.tsv");
        assertEquals(List.of("MENU\t\t", "PERSON\t1001\tAsha Rao\tFIN\t1\t1", "PERSON\t1003\tChen Li\tHR\t0\t0",
                "PEOPLE\t202604\t202612\t1\t1\t", "MONTH\t202606\t0\t1"), shown.subList(0, 5));
        assertEquals("MONTHS\t1001\tAsha Rao", shown.get(11));
        assertEquals("MONTHS\t1003\tChen Li", shown.get(19));
        assertEquals(List.of("MENU\t2\t", "MENU\t3\tReport printed", "MENU\t9\tChoose an option from the list"),
                shown.subList(20, 23));
        assertEquals(23, shown.size());
    }

    @Test
    public void aWrongAnswerStopsTheSessionButKeepsTheDaysSavedBefore() throws IOException {
        file("SESSION.tsv", "ENTRY\tENTER\t1003\t20260601\t20260601\tL\t", "PEOPLE\tENTER");
        assertEquals(1, run("session", "attent"));
        assertEquals("1003,20260601,L,", file("ATDAY.csv").get(4));
    }

    @Test
    public void wrongUseGivesExitCodeTwo() {
        assertEquals(2, AttendanceCli.run(new String[0], new PrintStream(OutputStream.nullOutputStream())));
        assertEquals(2, run("attrpt", "2026", "202612"));
        assertEquals(2, run("session", "attcnt"));
    }
}
