package com.example.catalog.search;

import java.util.List;

public record SearchPage(List<ProductSummary> items, int page, int size, long total, long totalPages) {

    public static SearchPage of(List<ProductSummary> items, SearchCriteria criteria, long total) {
        return new SearchPage(items, criteria.page(), criteria.size(), total, totalPages(total, criteria.size()));
    }

    /** ceil(total / size), and 0 when there are no results. */
    static long totalPages(long total, int size) {
        return total == 0 ? 0 : (total + size - 1) / size;
    }
}
