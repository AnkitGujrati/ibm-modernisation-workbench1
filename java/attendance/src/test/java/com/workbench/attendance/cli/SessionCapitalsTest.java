package com.workbench.attendance.cli;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** ATTENTD lines 17 and 20 have no CHECK(LC): the screen turns typed letters into capitals (ATTENT-R07, R13). */
public class SessionCapitalsTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    /**
     * 6, 7 and 8 April 2026 are Monday to Wednesday. l saves 6 and 7, w replaces 7 with an empty reason, d deletes 6.
     * The row of 8 April came from outside: its small letters stay.
     */
    @Test
    public void typedLettersBecomeCapitalsAndStoredOnesStay() throws IOException {
        Path root = folder.getRoot().toPath();
        Files.write(root.resolve("ATEMP.csv"), List.of("AEEMPN,AENAME,AEDEPT", "1001,Asha Rao,FIN"));
        Files.write(root.resolve("ATDAY.csv"), List.of("ADEMPN,ADDATE,ADTYPE,ADREAS", "1001,20260408,W,Home"));
        Files.write(root.resolve("SESSION.tsv"), List.of("ENTRY\tENTER\t1001\t20260406\t20260407\tl\tFamily",
                "ENTRY\tENTER\t1001\t20260407\t20260407\tw", "ENTRY\tENTER\t1001\t20260406\t20260406\td",
                "ENTRY\tENTER\t1001\t20260406\t20260406\tx", "ENTRY\tF3"));
        assertEquals(0, AttendanceCli.run(new String[] {"session", root.toString(), "attent"},
                new PrintStream(OutputStream.nullOutputStream())));
        assertEquals(List.of("ADEMPN,ADDATE,ADTYPE,ADREAS", "1001,20260407,W,", "1001,20260408,W,Home"),
                Files.readAllLines(root.resolve("ATDAY.csv")));
        assertEquals(List.of("ENTRY\t\t\t\t\t\t\t",
                "ENTRY\t1001\tAsha Rao\t20260406\t20260407\tL\tFAMILY\t2 days saved",
                "ENTRY\t1001\tAsha Rao\t20260407\t20260407\tW\t\t1 days saved",
                "ENTRY\t1001\tAsha Rao\t20260406\t20260406\tD\t\t1 days deleted",
                "ENTRY\t1001\tAsha Rao\t20260406\t20260406\tX\t\tType must be L, W or D"),
                Files.readAllLines(root.resolve("SCREENS.tsv")));
    }
}
