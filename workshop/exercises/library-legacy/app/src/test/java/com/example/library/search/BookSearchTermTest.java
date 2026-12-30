package com.example.library.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BookSearchTermTest {

    @Test
    void blankOrMissingTermsMeanNoFilter() {
        assertThat(BookSearchCriteria.of(null).isEmpty()).isTrue();
        assertThat(BookSearchCriteria.of("").isEmpty()).isTrue();
        assertThat(BookSearchCriteria.of("   ").isEmpty()).isTrue();
        assertThat(BookSearchCriteria.none().isEmpty()).isTrue();
    }

    @Test
    void termIsStripped() {
        assertThat(BookSearchCriteria.of("  herb ").term()).isEqualTo("herb");
    }

    @Test
    void likeWildcardsAndEscapeCharacterAreEscaped() {
        assertThat(SearchPatternUtils.escapeLikeWildcards("50%_off!")).isEqualTo("50!%!_off!!");
        assertThat(SearchPatternUtils.escapeLikeWildcards("plain")).isEqualTo("plain");
    }
}
