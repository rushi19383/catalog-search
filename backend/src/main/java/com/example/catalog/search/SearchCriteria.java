package com.example.catalog.search;

import com.example.catalog.product.Category;
import java.util.Locale;
import java.util.Optional;

/**
 * Validated, normalized search input. All parsing lives here (pure Java, no Spring) so the rules
 * in the spec are unit-testable without a web layer or database.
 */
public record SearchCriteria(String prefix, Optional<Category> category, int page, int size) {

    public static final int MAX_QUERY_LENGTH = 80;
    public static final int MAX_PAGE = 1000;
    public static final int MIN_SIZE = 1;
    public static final int MAX_SIZE = 100;
    public static final int DEFAULT_SIZE = 20;

    /**
     * @param rawQuery    free text; trimmed and lower-cased with {@link Locale#ROOT}
     * @param rawCategory blank for all, otherwise an exact (case-sensitive) {@link Category} name
     * @param rawPage     zero-based page, 0..1000, default 0
     * @param rawSize     page size, 1..100, default 20
     * @throws InvalidSearchException on any invalid parameter
     */
    public static SearchCriteria parse(String rawQuery, String rawCategory, String rawPage, String rawSize) {
        String prefix = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        if (prefix.length() > MAX_QUERY_LENGTH) {
            throw new InvalidSearchException("q", "must be at most " + MAX_QUERY_LENGTH + " characters");
        }
        return new SearchCriteria(
                prefix,
                parseCategory(rawCategory),
                parseInt("page", rawPage, 0, 0, MAX_PAGE),
                parseInt("size", rawSize, DEFAULT_SIZE, MIN_SIZE, MAX_SIZE));
    }

    private static Optional<Category> parseCategory(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            return Optional.empty();
        }
        for (Category c : Category.values()) {
            if (c.name().equals(value)) {
                return Optional.of(c);
            }
        }
        throw new InvalidSearchException("category", "must be one of TOOLS, OFFICE, ELECTRONICS");
    }

    private static int parseInt(String name, String raw, int defaultValue, int min, int max) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        int value;
        try {
            value = Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSearchException(name, "must be an integer between " + min + " and " + max);
        }
        if (value < min || value > max) {
            throw new InvalidSearchException(name, "must be between " + min + " and " + max);
        }
        return value;
    }

    /** Number of documents to skip in Mongo. Bounded: at most 1000 * 100 = 100,000. */
    public long offset() {
        return (long) page * size;
    }
}
