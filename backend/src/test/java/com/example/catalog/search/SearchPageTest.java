package com.example.catalog.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SearchPageTest {

    @ParameterizedTest(name = "total={0}, size={1} -> {2} pages")
    @CsvSource({"0, 20, 0", "1, 20, 1", "3, 2, 2", "4, 2, 2", "50007, 100, 501", "100, 100, 1"})
    void totalPagesIsCeilingAndZeroWhenEmpty(long total, int size, long expected) {
        assertThat(SearchPage.totalPages(total, size)).isEqualTo(expected);
    }
}
