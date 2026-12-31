package com.workbench.custlst.cli;

import static com.workbench.custlst.support.Customers.SAMPLE_PAGE;
import static org.junit.Assert.assertEquals;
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

/** The command line: from CUSTMAST.csv to the printed text, and the exit codes 0, 1 and 2. */
public class CustomerListingCliTest {
    /** The columns of CUSTMAST.pf, in its order. */
    private static final String HEADER = "CMCUST,CMNAME,CMTYPE,CMSTAT,CMCRLM,CMBAL,CMREGN,CMTERM,CMSLSP,CMCHGD";
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 5);

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();

    @Before
    public void sample() throws IOException {
        table(HEADER, row(9999999, "Last Number", "C", "100.00", "001"), row(45678, "Zero Balance", "A", "0.00", "WST"),
                row(20, "Old Paper Co", "H", "40.00", ""), row(123, "Blue Tools", "A", "1234567.89", "EST"),
                row(7, "Mango Exports", "", "-30.10", "EST"), row(5, "Acme Supply", "A", "2.50", ""));
    }

    /** The other columns have values that would show in the report if they were mixed up. */
    private static String row(int number, String name, String status, String balance, String region) {
        return String.join(",", String.valueOf(number), name, "T", status, "77777.77", balance, region, "30", "88888",
                "2026-12-01");
    }

    private Path file() {
        return folder.getRoot().toPath().resolve("CUSTMAST.csv");
    }

    private void table(String... lines) throws IOException {
        Files.write(file(), List.of(lines));
    }

    private int runPlain(PrintStream to, String... args) {
        return CustomerListingCli.run(args, TODAY, to, new PrintStream(errors, true, StandardCharsets.UTF_8));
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

    private String errorText() {
        return errors.toString(StandardCharsets.UTF_8);
    }

    private static String text(List<String> lines) {
        return String.join("\n", lines) + "\n";
    }

    /** From the first input to the last output; the file is only read. */
    @Test
    public void theWholeReportAndTheFileIsNotChanged() throws IOException {
        List<String> before = Files.readAllLines(file());
        assertEquals(0, run());
        assertEquals(text(SAMPLE_PAGE), printed());
        assertEquals("", errorText());
        assertEquals("a second run gives the same report", 0, run());
        assertEquals(text(SAMPLE_PAGE), printed());
        assertEquals(before, Files.readAllLines(file()));
        assertEquals(1, folder.getRoot().list().length);
    }

    /** CUSTLST-R16: a file with only the column names. */
    @Test
    public void anEmptyTableIsNoError() throws IOException {
        table(HEADER);
        assertEquals(0, run());
        assertEquals("\n Total                .00\n", printed());
    }

    /**
     * Overflow at line 10: the 'No region' total on line 10 fills page 1, and EST starts page 2 on lines 7 and 8, with
     * its total on line 10. WST and its total are then on lines 7 and 9 of page 3, and 001 is on line 10.
     */
    @Test
    public void theOptionsSetDateOrderAndPages() {
        assertEquals(0,
                run("--date", "20261109", "--date-order", "dmy", "--page-length", "20", "--overflow-line", "10"));
        List<String> start = new ArrayList<>(SAMPLE_PAGE.subList(0, 6));
        start.set(2, start.get(2).replace(" 1/05/27", " 9/11/26"));
        List<String> pages = new ArrayList<>();
        for (int[] part : new int[][] {{6, 10}, {10, 14}, {14, 22}}) {
            List<String> page = new ArrayList<>(start);
            page.set(2, page.get(2).replace("0001", "000" + (pages.size() + 1)));
            page.addAll(SAMPLE_PAGE.subList(part[0], part[1]));
            pages.add(text(page));
        }
        assertEquals(String.join("\f", pages), printed());
        assertEquals(0, run("--date", "20261109", "--date-order", "ymd"));
        assertTrue(printed(), printed().contains(" 26/11/09 "));
        assertEquals(0, run("--date", "20261109", "--date-order", "mdy"));
        assertTrue(printed(), printed().contains(" 11/09/26 "));
    }

    /** CUSTLST-R18: a row that cannot be read stops the run with an error, and no half report is printed. */
    @Test
    public void aWrongRowHalfwayPrintsNothing() throws IOException {
        String good = row(3, "Name", "A", "1.00", "EST");
        String[] wrong = {good.replace("3,", "x,"), row(10000000, "Name", "A", "1.00", "EST"),
            row(3, "Name", "A", "1.001", "EST"), row(3, "Na,me", "A", "1.00", "EST"),
            row(3, "Name", "AB", "1.00", "EST"), row(3, "Name", "A", "1.00", "EAST"), "3,Name,A,1.00,EST",
            row(1, "Again", "A", "1.00", "EST")};
        for (String row : wrong) {
            table(HEADER, row(1, "First", "A", "1.00", "EST"), row(2, "Second", "A", "2.00", "WST"), row,
                    row(4, "Last", "A", "4.00", "WST"));
            assertEquals(row, 1, run());
            assertEquals(row, "", printed());
            assertTrue(row, errorText().contains("CUSTMAST.csv line 4: "));
        }
    }

    @Test
    public void aMissingFileOrWrongHeaderIsExitCode1() throws IOException {
        table("CMCUST,CMNAME,CMREGN,CMSTAT,CMBAL", "1,Name,EST,A,1.00");
        assertEquals(1, run());
        Files.write(file(), new byte[0]);
        assertEquals(1, run());
        Files.delete(file());
        assertEquals(1, run());
        assertEquals("", printed());
        assertTrue(errorText(), errorText().contains("CUSTMAST.csv"));
    }

    @Test
    public void outputThatCannotBeWrittenIsExitCode1() {
        OutputStream full = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("disk full");
            }
        };
        assertEquals(1, runPlain(new PrintStream(full), folder.getRoot().toString()));
        assertTrue(errorText().contains("could not be written"));
    }

    @Test
    public void wrongArgumentsAreExitCode2() {
        String[][] wrong = {{"extra"}, {"--date"}, {"--date", "20260230"}, {"--date", "2026-12-31"},
            {"--date-order", "ydm"}, {"--page-length", "x"}, {"--overflow-line", "67"}, {"--overflow-line", "6"},
            {"--colour", "red"}};
        for (String[] args : wrong) {
            assertEquals(String.join(" ", args), 2, run(args));
            assertEquals("", printed());
            assertTrue(errorText().contains("Usage: "));
        }
        assertEquals("no folder", 2, runPlain(new PrintStream(output)));
        assertEquals("nothing was printed", 0, output.size());
    }
}
