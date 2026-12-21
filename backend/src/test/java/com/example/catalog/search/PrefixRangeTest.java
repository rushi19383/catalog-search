package com.example.catalog.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Checks the range bound the same way MongoDB compares strings: by UTF-8 bytes. */
class PrefixRangeTest {

    @Test
    void everyStringWithThePrefixFallsInsideTheRange() {
        String prefix = "alpha";
        String upper = PrefixRange.upperBound(prefix);

        for (String candidate : new String[] {"alpha", "alpha drill", "alphaz", "alpha\uFFFF", "alpha😀"}) {
            assertThat(compareUtf8(candidate, prefix)).isGreaterThanOrEqualTo(0);
            assertThat(compareUtf8(candidate, upper)).as(candidate).isLessThan(0);
        }
    }

    @Test
    void stringsWithoutThePrefixFallOutsideTheRange() {
        String prefix = "alpha";
        String upper = PrefixRange.upperBound(prefix);

        assertThat(compareUtf8("alph", prefix)).isLessThan(0);
        assertThat(compareUtf8("alphb", upper)).isGreaterThan(0);
        assertThat(compareUtf8("beta", upper)).isGreaterThan(0);
    }

    private static int compareUtf8(String a, String b) {
        return Arrays.compareUnsigned(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
