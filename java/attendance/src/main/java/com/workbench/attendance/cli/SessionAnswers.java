package com.workbench.attendance.cli;

import com.workbench.attendance.service.ScreenKey;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * The answers of a user, from SESSION.tsv: one line per screen with the screen name, the key and the input fields,
 * separated by tabs. Fields at the end of a line may be missing and are then empty.
 */
class SessionAnswers {
    private static final Map<String, ScreenKey> KEYS =
            Map.of("ENTER", ScreenKey.ENTER, "F3", ScreenKey.EXIT, "F12", ScreenKey.CANCEL);

    /** One line of the file. */
    static final class Answer {
        private static final Answer EXIT = new Answer(0, "", ScreenKey.EXIT, List.of());

        private final int line;
        private final String screen;
        private final ScreenKey key;
        private final List<String> fields;

        private Answer(int line, String screen, ScreenKey key, List<String> fields) {
            this.line = line;
            this.screen = screen;
            this.key = key;
            this.fields = fields;
        }

        ScreenKey key() {
            return key;
        }

        String text(int field) {
            return field < fields.size() ? fields.get(field) : "";
        }

        /** A number field takes digits only; left empty it holds the given value. */
        int number(int field, int digits, int ifEmpty) {
            String typed = text(field).strip();
            if (typed.isEmpty()) {
                return ifEmpty;
            }
            if (!typed.matches("[0-9]{1," + digits + "}")) {
                throw error("'" + typed + "' is not a number of at most " + digits + " digits");
            }
            return Integer.parseInt(typed);
        }

        IllegalArgumentException error(String message) {
            return new IllegalArgumentException("SESSION.tsv line " + line + ": " + message);
        }
    }

    private final Deque<Answer> answers = new ArrayDeque<>();

    SessionAnswers(Path file) {
        List<String> lines = TextFile.read(file);
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).isBlank()) {
                answers.add(parse(i + 1, lines.get(i)));
            }
        }
    }

    private static Answer parse(int line, String text) {
        List<String> parts = List.of(text.split("\t", -1));
        String keyName = parts.size() < 2 ? "" : parts.get(1).strip();
        Answer answer = new Answer(line, parts.get(0).strip(), KEYS.get(keyName),
                parts.subList(Math.min(2, parts.size()), parts.size()));
        if (answer.key == null) {
            throw answer.error("the key must be ENTER, F3 or F12, not '" + keyName + "'");
        }
        return answer;
    }

    /**
     * Returns the next answer, which must be for this screen, or F3 when there are none left.
     *
     * @param fieldCount how many input fields the screen has
     * @param hasF12 if not, F12 does what it does on the 5250 screen: nothing reaches the program, which keeps waiting
     */
    Answer next(String screen, int fieldCount, boolean hasF12) {
        while (!answers.isEmpty()) {
            Answer answer = answers.remove();
            if (!answer.screen.equals(screen)) {
                throw answer.error("the program shows screen " + screen + ", but the answer is for " + answer.screen);
            }
            if (answer.key == ScreenKey.ENTER
                    && answer.fields.stream().skip(fieldCount).anyMatch(field -> !field.isBlank())) {
                throw answer.error("screen " + screen + " has only " + fieldCount + " input fields");
            }
            if (hasF12 || answer.key != ScreenKey.CANCEL) {
                return answer;
            }
        }
        return Answer.EXIT;
    }
}
