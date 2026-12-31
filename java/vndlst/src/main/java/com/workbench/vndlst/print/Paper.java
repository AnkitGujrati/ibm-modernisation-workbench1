package com.workbench.vndlst.print;

import java.util.ArrayList;
import java.util.List;

/** The pages of one report while they are printed, and the line that the printer is on. */
class Paper {
    private final int pageLength;
    private final List<List<String>> pages = new ArrayList<>();
    private int line;

    Paper(int pageLength) {
        this.pageLength = pageLength;
    }

    void startPage(int firstLine) {
        pages.add(new ArrayList<>());
        line = firstLine;
    }

    /** Moves down. Beyond the end of the page it goes on counting from the top of the next page. */
    void moveDown(int lines) {
        line += lines;
        if (line > pageLength) {
            startPage(line - pageLength);
        }
    }

    void print(String text) {
        List<String> page = pages.get(pages.size() - 1);
        while (page.size() < line - 1) {
            page.add("");
        }
        page.add(text);
    }

    int line() {
        return line;
    }

    int pageCount() {
        return pages.size();
    }

    List<PrintedPage> pages() {
        return pages.stream().map(PrintedPage::new).toList();
    }
}
