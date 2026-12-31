package com.workbench.custlst.print;

import java.util.ArrayList;
import java.util.List;

/** The pages of one report while they are printed, and the line that the printer is on. */
class Paper {
    private final int pageLength;
    private final int overflowLine;
    private final List<List<String>> pages = new ArrayList<>();
    /** Zero until something is printed: the printer is just above line 1 of the first page. */
    private int line;
    private boolean full;

    Paper(int pageLength, int overflowLine) {
        this.pageLength = pageLength;
        this.overflowLine = overflowLine;
        addPage();
    }

    /** Goes to the line on this page, or on a new page if the printer is already there or below it. */
    void skipTo(int target) {
        if (line >= target) {
            addPage();
        }
        line = target;
        full = false;
    }

    /**
     * Moves down. Beyond the end of the page it goes on counting from the top of the next page. That passes the
     * overflow line, so it fills the page too.
     */
    void moveDown(int lines) {
        line += lines;
        if (line > pageLength) {
            line -= pageLength;
            addPage();
            full = true;
        }
    }

    void print(String text) {
        List<String> page = pages.get(pages.size() - 1);
        while (page.size() < line - 1) {
            page.add("");
        }
        page.add(text);
        if (line >= overflowLine) {
            full = true;
        }
    }

    /**
     * CUSTLST-R14: whether a line was printed on or below the overflow line, or beyond the page. As in the RPG this
     * stays true until the next skip, also when the printer is already on the next page.
     */
    boolean isFull() {
        return full;
    }

    int pageCount() {
        return pages.size();
    }

    List<PrintedPage> pages() {
        return pages.stream().map(PrintedPage::new).toList();
    }

    private void addPage() {
        pages.add(new ArrayList<>());
    }
}
