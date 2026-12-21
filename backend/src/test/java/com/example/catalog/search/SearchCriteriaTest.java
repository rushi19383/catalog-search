package com.example.catalog.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.catalog.product.Category;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SearchCriteriaTest {

    @Test
    void appliesDefaultsWhenNothingIsGiven() {
        SearchCriteria c = SearchCriteria.parse(null, null, null, null);

        assertThat(c).isEqualTo(new SearchCriteria("", Optional.empty(), 0, 20));
    }

    @Test
    void trimsAndLowercasesQueryWithRootLocale() {
        assertThat(SearchCriteria.parse("  ALPHA ", "", "0", "20").prefix()).isEqualTo("alpha");
        // Locale.ROOT: "I" must not become the Turkish dotless "ı".
        assertThat(SearchCriteria.parse("ITEM", null, null, null).prefix()).isEqualTo("item");
    }

    @Test
    void keepsRegexCharactersAsLiteralText() {
        assertThat(SearchCriteria.parse(".*", null, null, null).prefix()).isEqualTo(".*");
        assertThat(SearchCriteria.parse("A+B", null, null, null).prefix()).isEqualTo("a+b");
    }

    @Test
    void acceptsQueryOfExactly80CharactersAfterTrim() {
        String eighty = "a".repeat(80);
        assertThat(SearchCriteria.parse("  " + eighty + "  ", null, null, null).prefix()).hasSize(80);
        assertThatThrownBy(() -> SearchCriteria.parse(eighty + "b", null, null, null))
                .isInstanceOf(InvalidSearchException.class)
                .extracting(e -> ((InvalidSearchException) e).parameter()).isEqualTo("q");
    }

    @Test
    void parsesExactCategoryAndTreatsBlankAsAll() {
        assertThat(SearchCriteria.parse("", " TOOLS ", null, null).category()).contains(Category.TOOLS);
        assertThat(SearchCriteria.parse("", "   ", null, null).category()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"TO", "tools", "Tools", "'TOOLS,OFFICE'"})
    void rejectsUnknownOrWrongCaseCategory(String category) {
        assertThatThrownBy(() -> SearchCriteria.parse("", category, null, null))
                .isInstanceOf(InvalidSearchException.class)
                .hasMessageContaining("category");
    }

    @ParameterizedTest(name = "page={0}, size={1} -> invalid {2}")
    @CsvSource({
            "-1,   20,  page",
            "1001, 20,  page",
            "abc,  20,  page",
            "1.5,  20,  page",
            "0,    0,   size",
            "0,    101, size",
            "0,    ten, size",
            "0,    -5,  size",
            "0,    99999999999, size"
    })
    void rejectsOutOfRangeOrNonNumericPaging(String page, String size, String parameter) {
        assertThatThrownBy(() -> SearchCriteria.parse("", null, page, size))
                .isInstanceOf(InvalidSearchException.class)
                .extracting(e -> ((InvalidSearchException) e).parameter()).isEqualTo(parameter);
    }

    @Test
    void acceptsPagingBoundaries() {
        assertThat(SearchCriteria.parse("", null, "1000", "100"))
                .extracting(SearchCriteria::page, SearchCriteria::size)
                .containsExactly(1000, 100);
        assertThat(SearchCriteria.parse("", null, "0", "1").size()).isEqualTo(1);
    }

    @Test
    void offsetIsPageTimesSize() {
        assertThat(SearchCriteria.parse("", null, "3", "25").offset()).isEqualTo(75);
        assertThat(SearchCriteria.parse("", null, "1000", "100").offset()).isEqualTo(100_000);
    }
}
