package com.workbench.custlst.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

/** CUSTLST-R02. The hexadecimal codes come from the published table of code page 37. */
public class CodePage37Test {
    /**
     * Blank 40, . 4B, &amp; 50, - 60, / 61, # 7B, a 81, i 89, j 91, r 99, ~ A1, s A2, z A9, { C0, A C1, I C9, } D0,
     * J D1, R D9, \ E0, S E2, Z E9, 0 F0, 9 F9.
     */
    @Test
    public void everyKindOfCharacterHasItsPlace() {
        assertAscending(List.of(" ", ".", "&", "-", "/", "#", "a", "i", "j", "r", "~", "s", "z", "{", "A", "I", "}",
                "J", "R", "\\", "S", "Z", "0", "9"));
    }

    /** From left to right, and a shorter text counts as filled up with blanks. */
    @Test
    public void textIsComparedByCharacter() {
        assertAscending(
                List.of("", "  A", " A", " 1", "-A1", "ES", "ES-", "ESt", "EST", "ES0", "E0", "0", "001", "01"));
        assertEquals(0, CodePage37.compare("ES", "ES "));
        assertEquals(0, CodePage37.compare("", "   "));
    }

    private static void assertAscending(List<String> texts) {
        for (int i = 0; i < texts.size(); i++) {
            for (int j = 0; j < texts.size(); j++) {
                int order = CodePage37.compare(texts.get(i), texts.get(j));
                String pair = "'" + texts.get(i) + "' and '" + texts.get(j) + "' give " + order;
                assertTrue(pair, Integer.signum(order) == Integer.compare(i, j));
            }
        }
    }
}
