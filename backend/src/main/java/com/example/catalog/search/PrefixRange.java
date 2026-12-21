package com.example.catalog.search;

/**
 * Turns a literal prefix into a half-open string range {@code [prefix, upperBound)}.
 *
 * <p>We deliberately do not build a regex from user input: {@code ".*"} or {@code "A+B"} must be
 * matched literally. A range on {@code nameKey} is literal by construction and is also the most
 * index-friendly predicate (a bounded IXSCAN). MongoDB compares strings by their UTF-8 bytes under
 * the default (simple) collation, so every string starting with {@code prefix} sorts at or after
 * {@code prefix} and before {@code prefix + U+10FFFF} (the largest code point, UTF-8 {@code F4 8F BF BF}).
 */
public final class PrefixRange {

    static final String MAX_CODE_POINT = new String(Character.toChars(Character.MAX_CODE_POINT));

    private PrefixRange() {
    }

    public static String upperBound(String prefix) {
        return prefix + MAX_CODE_POINT;
    }
}
