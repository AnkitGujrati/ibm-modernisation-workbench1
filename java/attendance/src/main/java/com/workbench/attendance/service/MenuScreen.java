package com.workbench.attendance.service;

import java.util.OptionalInt;

/** The menu screen. Whatever user interface is built later implements this. */
public interface MenuScreen {
    /**
     * Shows the menu with an empty option field, whatever was chosen before.
     *
     * @param message the text for the user, or empty
     * @return the option typed, 0 if none, or empty when the user presses F3
     */
    OptionalInt askOption(String message);
}
