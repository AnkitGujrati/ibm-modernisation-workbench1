package com.workbench.attsnd.service;

/** What a message tells HR about a day. */
enum Verb {
    /** A day that HR does not have. */
    PROCESS("Process"),
    /** A day that HR has with another type or reason. */
    CHANGE("Change"),
    /** A day that HR has and that was deleted here. */
    CANCEL("Cancel");

    private final String text;

    Verb(String text) {
        this.text = text;
    }

    /** The word as it stands in the message. */
    String text() {
        return text;
    }
}
