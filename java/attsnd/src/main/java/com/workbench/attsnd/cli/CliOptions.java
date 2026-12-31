package com.workbench.attsnd.cli;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The arguments of the command line.
 *
 * @param clock the moment of each message
 */
record CliOptions(Path folder, LocalDate jobDate, Supplier<LocalDateTime> clock) {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("uuuuMMdd").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HHmmss").withResolverStyle(ResolverStyle.STRICT);

    /**
     * Reads the arguments. With a time, every message is made at that time of the job date. Without one, messages have
     * the real moment, also if the job date is another day.
     *
     * @param systemClock used for what the arguments leave out
     * @throws RuntimeException if the arguments are wrong
     */
    static CliOptions parse(String[] args, Supplier<LocalDateTime> systemClock) {
        List<String> values = new ArrayList<>();
        LocalDate jobDate = systemClock.get().toLocalDate();
        LocalTime time = null;
        for (int i = 0; i < args.length; i++) {
            if (!args[i].startsWith("--")) {
                values.add(args[i]);
                continue;
            }
            String option = args[i++];
            if (i == args.length) {
                throw new IllegalArgumentException(option + " needs a value");
            }
            switch (option) {
                case "--date" -> jobDate = LocalDate.parse(args[i], DATE);
                case "--time" -> time = LocalTime.parse(args[i], TIME);
                default -> throw new IllegalArgumentException("Unknown option " + option);
            }
        }
        if (values.size() != 1) {
            throw new IllegalArgumentException("Expected one folder but found " + values.size() + " values");
        }
        LocalDateTime fixed = time == null ? null : jobDate.atTime(time);
        return new CliOptions(Path.of(values.get(0)), jobDate, fixed == null ? systemClock : () -> fixed);
    }
}
