package com.workbench.attendance.cli;

import com.workbench.attendance.service.ScreenKey;
import java.util.List;

/**
 * One line of SESSION.tsv: what the user did on one screen.
 *
 * @param line the line number in the file, for messages
 * @param values what was typed in each field; empty or missing if the user did not touch the field
 */
record SessionAction(int line, String screen, ScreenKey key, List<String> values) {
    private static final String CLEARED = "*CLEAR";

    static SessionAction parse(int line, String text) {
        List<String> parts = List.of(text.split("\t", -1));
        if (parts.size() < 2) {
            throw new IllegalArgumentException("SESSION.tsv line " + line + ": expected a screen and a key");
        }
        ScreenKey key = switch (parts.get(1)) {
            case "ENTER" -> ScreenKey.ENTER;
            case "F3" -> ScreenKey.EXIT;
            case "F12" -> ScreenKey.CANCEL;
            default -> throw new IllegalArgumentException(
                    "SESSION.tsv line " + line + ": the key must be ENTER, F3 or F12, not '" + parts.get(1) + "'");
        };
        return new SessionAction(line, parts.get(0), key, parts.subList(2, parts.size()));
    }

    /** Returns the text sent for a field: the text shown, unless the user typed another one or emptied the field. */
    String text(int field, String shown) {
        String typed = field < values.size() ? values.get(field) : "";
        if (typed.isEmpty()) {
            return shown;
        }
        return typed.equals(CLEARED) ? "" : typed;
    }

    /** The same for a field with a whole number, where empty is 0. */
    int number(int field, int shown) {
        String sent = text(field, String.valueOf(shown));
        try {
            return sent.isEmpty() ? 0 : Integer.parseInt(sent);
        } catch (NumberFormatException e) {
            throw wrong("'" + sent + "' is not a whole number");
        }
    }

    IllegalArgumentException wrong(String reason) {
        return new IllegalArgumentException("SESSION.tsv line " + line + ": " + reason);
    }
}
