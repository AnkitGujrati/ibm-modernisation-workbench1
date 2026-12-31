package com.workbench.vndlst.cli;

import com.workbench.vndlst.print.PrintedPage;
import com.workbench.vndlst.print.VendorListingPrinter;
import com.workbench.vndlst.service.VendorListing;
import com.workbench.vndlst.service.VendorListingService;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/** Prints the vendor listing of VENDMAST.csv, to compare the Java with the RPG on the same data. */
public final class VendorListingCli {
    private static final String USAGE = """
            Usage: VendorListingCli <folder with VENDMAST.csv> [Y|N] [options]
              Y  all vendors    N  active vendors only
              --date yyyymmdd            job date in the heading, today if left out
              --date-order mdy|dmy|ymd   mdy if left out
              --page-length <lines>      66 if left out
              --overflow-line <line>     60 if left out""";
    private static final String FORM_FEED = "\f";
    private static final int OK = 0;
    private static final int FAILED = 1;
    private static final int WRONG_USE = 2;

    private VendorListingCli() {
    }

    public static void main(String[] args) {
        PrintStream output =
                new PrintStream(new FileOutputStream(FileDescriptor.out), false, StandardCharsets.UTF_8);
        System.exit(run(args, LocalDate.now(), output, System.err));
    }

    /** Returns the exit code: 0 done, 1 the data is wrong or the listing failed, 2 wrong arguments. */
    static int run(String[] args, LocalDate today, PrintStream output, PrintStream errors) {
        CliOptions options;
        try {
            options = CliOptions.parse(args, today);
        } catch (RuntimeException e) {
            errors.println(e.getMessage());
            errors.println(USAGE);
            return WRONG_USE;
        }
        try {
            VendorListing listing =
                    new VendorListingService(VendorFile.read(options.folder())).list(options.selection());
            output.print(text(new VendorListingPrinter(options.page()).print(listing)));
        } catch (RuntimeException e) {
            errors.println("The vendor listing stopped: " + e.getMessage());
            return FAILED;
        }
        if (output.checkError()) {
            errors.println("The vendor listing could not be written");
            return FAILED;
        }
        return OK;
    }

    /** The pages with a form feed in between. Every line ends with a line feed on every system. */
    private static String text(List<PrintedPage> pages) {
        StringBuilder text = new StringBuilder();
        for (PrintedPage page : pages) {
            text.append(text.isEmpty() ? "" : FORM_FEED);
            page.lines().forEach(line -> text.append(line).append('\n'));
        }
        return text.toString();
    }
}
