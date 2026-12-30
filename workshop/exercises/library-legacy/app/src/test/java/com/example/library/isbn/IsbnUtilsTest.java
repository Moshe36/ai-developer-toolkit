package com.example.library.isbn;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IsbnUtilsTest {

    @Test
    void normalizeStripsHyphensAndSpaces() {
        assertThat(IsbnUtils.normalize("978-0-306 40615-7")).isEqualTo("9780306406157");
        assertThat(IsbnUtils.normalize("0-8044-2957-x")).isEqualTo("080442957X");
        assertThat(IsbnUtils.normalize(null)).isNull();
    }

    @Test
    void acceptsValidIsbn13AndIsbn10() {
        assertThat(IsbnUtils.isValid("978-0-306-40615-7")).isTrue();
        assertThat(IsbnUtils.isValid("0-306-40615-2")).isTrue();
        assertThat(IsbnUtils.isValid("0 8044 2957 X")).isTrue();
        assertThat(IsbnUtils.isValid("080442957x")).isTrue();
    }

    @Test
    void rejectsBadChecksumsShapesAndLengths() {
        assertThat(IsbnUtils.isValid("978-0-306-40615-8")).isFalse();
        assertThat(IsbnUtils.isValid("0-306-40615-3")).isFalse();
        assertThat(IsbnUtils.isValid("12345")).isFalse();
        assertThat(IsbnUtils.isValid("")).isFalse();
        assertThat(IsbnUtils.isValid("   ")).isFalse();
        assertThat(IsbnUtils.isValid("97803064061X7")).isFalse();
        assertThat(IsbnUtils.isValid("030640615X")).isFalse();
        assertThat(IsbnUtils.isValid(null)).isFalse();
    }
}
