package com.workbench.custlst.model;

import java.nio.charset.Charset;
import java.util.Arrays;

/**
 * The text order of EBCDIC code page 37: blank, most signs, small letters, capitals, digits. Java itself puts digits
 * before letters and capitals before small letters.
 *
 * <p>The code page is an assumption, because the repository does not show the character set of the table. It is part of
 * module jdk.charsets, which a normal Java installation has.
 */
public final class CodePage37 {
    private static final Charset CHARSET = Charset.forName("IBM037");

    private CodePage37() {
    }

    /** Compares character by character. The shorter text counts as filled up with blanks, as in RPG. */
    public static int compare(String left, String right) {
        int length = Math.max(left.length(), right.length());
        return Arrays.compareUnsigned(bytes(left, length), bytes(right, length));
    }

    /** Returns the text, or fails if it has a character that is not in the code page: such a one has no place. */
    static String require(String text, String field) {
        if (!CHARSET.newEncoder().canEncode(text)) {
            throw new IllegalArgumentException(
                    field + " '" + text + "' has a character that is not in code page 37");
        }
        return text;
    }

    private static byte[] bytes(String text, int length) {
        return (text + " ".repeat(length - text.length())).getBytes(CHARSET);
    }
}
