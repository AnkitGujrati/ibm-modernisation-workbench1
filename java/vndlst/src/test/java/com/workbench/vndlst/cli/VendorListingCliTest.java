package com.workbench.vndlst.cli;

import static com.workbench.vndlst.support.Vendors.SAMPLE_PAGE;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The command line: from VENDMAST.csv to the printed text, and the exit codes 0, 1 and 2. */
public class VendorListingCliTest {
    private static final String HEADER = "VMVEND,VMNAME,VMSTAT,VMBAL";
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 5);

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();

    @Before
    public void sample() throws IOException {
        table(HEADER, "45678,Zero Balance,A,0.00", "20,Old Paper Co,H,500.00", "123,Blue Tools,A,-30.10",
                "7,Acme Supply,A,1234567.89");
    }

    private Path file() {
        return folder.getRoot().toPath().resolve("VENDMAST.csv");
    }

    private void table(String... lines) throws IOException {
        Files.write(file(), List.of(lines));
    }

    private int runPlain(PrintStream to, String... args) {
        return VendorListingCli.run(args, TODAY, to, new PrintStream(errors, true, StandardCharsets.UTF_8));
    }

    /** Runs with the folder in front of the arguments. */
    private int run(String... more) {
        List<String> args = new ArrayList<>(List.of(folder.getRoot().toString()));
        args.addAll(Arrays.asList(more));
        output.reset();
        errors.reset();
        return runPlain(new PrintStream(output, false, StandardCharsets.UTF_8), args.toArray(new String[0]));
    }

    private String printed() {
        return output.toString(StandardCharsets.UTF_8);
    }

    private static String text(List<String> lines) {
        return String.join("\n", lines) + "\n";
    }

    /** From the first input to the last output; the file is only read. */
    @Test
    public void theWholeReportAndTheFileIsNotChanged() throws IOException {
        List<String> before = Files.readAllLines(file());
        assertEquals(0, run("N"));
        assertEquals(text(SAMPLE_PAGE), printed());
        assertEquals("", errors.toString(StandardCharsets.UTF_8));
        assertEquals("a second run gives the same report", 0, run("N"));
        assertEquals(text(SAMPLE_PAGE), printed());
        assertEquals(before, Files.readAllLines(file()));
        assertEquals(1, folder.getRoot().list().length);
    }

    /** With Y vendor 20 comes in between, and the total is 1,234,537.79 + 500.00 = 1,235,037.79. */
    @Test
    public void choiceYAlsoListsVendorsOnHold() {
        List<String> expected = new ArrayList<>(SAMPLE_PAGE);
        expected.add(7, "    20           Old Paper Co                     H                500.00");
        expected.set(11, " Total owed       1,235,037.79");
        assertEquals(0, run("Y"));
        assertEquals(text(expected), printed());
    }

    @Test
    public void otherChoicesListActiveVendorsOnly() {
        for (String choice : new String[] {"y", "", " ", "1"}) {
            assertEquals(0, run(choice));
            assertEquals("choice '" + choice + "'", text(SAMPLE_PAGE), printed());
        }
    }

    @Test
    public void aMissingChoiceFailsOnlyWhenThereIsAVendor() throws IOException {
        assertEquals(1, run());
        assertEquals("", printed());
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("The caller must say"));
        table(HEADER);
        assertEquals(0, run());
        assertTrue(printed(), printed().endsWith("\n\n\n Total owed                .00\n"));
    }

    /** Overflow at line 8: two vendors on page 1, the third on page 2, with a form feed in between. */
    @Test
    public void theOptionsSetDateOrderAndPages() {
        assertEquals(0, run("--date", "20261109", "N", "--date-order", "dmy", "--page-length", "20",
                "--overflow-line", "8"));
        String[] pages = printed().split("\f", -1);
        assertEquals(2, pages.length);
        List<String> first = new ArrayList<>(SAMPLE_PAGE.subList(0, 8));
        first.set(2, first.get(2).replace(" 1/05/27", " 9/11/26"));
        assertEquals(text(first), pages[0]);
        List<String> second = new ArrayList<>(SAMPLE_PAGE.subList(0, 6));
        second.set(2, first.get(2).replace("0001", "0002"));
        second.addAll(SAMPLE_PAGE.subList(8, 11));
        assertEquals(text(second), pages[1]);
        assertEquals(0, run("N", "--date", "20261109", "--date-order", "ymd"));
        assertTrue(printed(), printed().contains(" 26/11/09 "));
        assertEquals(0, run("N", "--date", "20261109", "--date-order", "mdy"));
        assertTrue(printed(), printed().contains(" 11/09/26 "));
    }

    /** VNDLST-R14: a row that cannot be read stops the run with an error, and no half report is printed. */
    @Test
    public void aWrongRowHalfwayPrintsNothing() throws IOException {
        for (String row : new String[] {"x,Name,A,1.00", "100000,Name,A,1.00", "3,Name,A,1.001", "3,Name,A",
            "3,Na,me,A,1.00", "3,Name,AB,1.00", "1,Again,A,1.00"}) {
            table(HEADER, "1,First,A,1.00", "2,Second,A,2.00", row, "4,Last,A,4.00");
            assertEquals(row, 1, run("N"));
            assertEquals(row, "", printed());
            assertTrue(row, errors.toString(StandardCharsets.UTF_8).contains("VENDMAST.csv line 4: "));
        }
    }

    @Test
    public void aMissingFileOrWrongHeaderIsExitCode1() throws IOException {
        table("VMNAME,VMVEND,VMSTAT,VMBAL", "Name,1,A,1.00");
        assertEquals(1, run("N"));
        Files.write(file(), new byte[0]);
        assertEquals(1, run("N"));
        Files.delete(file());
        assertEquals(1, run("N"));
        assertEquals("", printed());
    }

    @Test
    public void outputThatCannotBeWrittenIsExitCode1() {
        OutputStream full = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("disk full");
            }
        };
        assertEquals(1, runPlain(new PrintStream(full), folder.getRoot().toString(), "N"));
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("could not be written"));
    }

    @Test
    public void wrongArgumentsAreExitCode2() {
        String[][] wrong = {{"N", "extra"}, {"YES"}, {"N", "--date"}, {"N", "--date", "20260230"},
            {"N", "--date", "2026-12-31"}, {"N", "--date-order", "ydm"}, {"N", "--page-length", "x"},
            {"N", "--overflow-line", "67"}, {"N", "--overflow-line", "6"}, {"N", "--colour", "red"}};
        for (String[] args : wrong) {
            assertEquals(String.join(" ", args), 2, run(args));
            assertEquals("", printed());
            assertTrue(errors.toString(StandardCharsets.UTF_8).contains("Usage: "));
        }
        assertEquals("no folder", 2, runPlain(new PrintStream(output)));
        assertFalse("nothing was printed", output.size() > 0);
    }
}
