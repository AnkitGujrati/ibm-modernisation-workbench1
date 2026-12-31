package com.workbench.custlst.print;

import java.util.List;

/** One page. The first element is line 1; lines after the last printed one are left out. */
public record PrintedPage(List<String> lines) {
    public PrintedPage {
        lines = List.copyOf(lines);
    }
}
