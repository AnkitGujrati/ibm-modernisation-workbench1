package com.workbench.payroll.cli;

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

/** The command line on CSV files. Good runs are compared with the RPG by tools/compare-payroll.js; here a stopped one. */
public class PayrollCliTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private void file(String table, String... lines) throws IOException {
        Files.write(folder.getRoot().toPath().resolve(table + ".csv"), List.of(lines));
    }

    private List<String> file(String table) throws IOException {
        return Files.readAllLines(folder.getRoot().toPath().resolve(table + ".csv"));
    }

    private int run(String step) {
        Path data = folder.getRoot().toPath();
        return PayrollCli.run(new String[] {step, data.toString(), "202651", "20261224"},
                new PrintStream(OutputStream.nullOutputStream()));
    }

    /** PAYCALC-R13, changed. Employee 2: 200 * 50000 * 1.5 = 15000000.00 does not fit OtPay (L36), so the run stops. */
    @Test
    public void aStoppedRunKeepsTheCardsBeforeTheFailure() throws IOException {
        file("EMPMAST", "EMEMPN,EMNAME,EMDEPT,EMRATE,EMSTAT,EMTYPE,EMSAL", "1,ANNA,HR,10.00,A,H,0.00",
                "2,BEN,HR,50000.00,A,H,0.00");
        file("TIMECARD", "TCEMPN,TCWEEK,TCHRS,TCOT,TCSTAT", "1,202651,1.00,0.00,A", "2,202651,1.00,200.00,A");
        file("PAYHIST", "PYEMPN,PYWEEK,PYGROS,PYTAX,PYNET");

        assertEquals(1, run("paycalc"));
        assertEquals(List.of("PYEMPN,PYWEEK,PYGROS,PYTAX,PYNET", "1,202651,10.00,0.00,10.00"), file("PAYHIST"));
        assertEquals(List.of("TCEMPN,TCWEEK,TCHRS,TCOT,TCSTAT", "1,202651,1.00,0.00,P", "2,202651,1.00,200.00,A"),
                file("TIMECARD"));
    }

    @Test
    public void wrongArgumentsGiveExitCodeTwo() {
        assertEquals(2, PayrollCli.run(new String[0], new PrintStream(OutputStream.nullOutputStream())));
        assertEquals(2, run("nothing"));
    }
}
