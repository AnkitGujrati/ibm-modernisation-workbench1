import org.junit.runner.JUnitCore;
import org.junit.runner.Result;

/** Runs JUnit 4 tests and also reports the skipped ones, which JUnitCore leaves out. */
public class RunTests {
    public static void main(String[] names) throws Exception {
        Class<?>[] tests = new Class<?>[names.length];
        for (int i = 0; i < names.length; i++) {
            tests[i] = Class.forName(names[i]);
        }
        Result r = JUnitCore.runClasses(tests);
        r.getFailures().forEach(f -> System.out.println("FAILED " + f.getTestHeader() + ": " + f.getMessage()));
        long skipped = r.getAssumptionFailureCount() + r.getIgnoreCount();
        System.out.println("run " + r.getRunCount() + ", passed " + (r.getRunCount() - r.getFailureCount() - r.getAssumptionFailureCount())
                + ", failed " + r.getFailureCount() + ", skipped " + skipped + (skipped > 0 ? " (database tests need Maven or GitHub Actions)" : ""));
        System.exit(r.wasSuccessful() ? 0 : 1);
    }
}
