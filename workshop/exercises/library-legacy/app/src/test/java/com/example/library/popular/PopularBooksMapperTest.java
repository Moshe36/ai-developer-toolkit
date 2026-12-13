package com.example.library.popular;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class PopularBooksMapperTest {

    private final PopularBooksMapper mapper = new PopularBooksMapper();

    @Test
    void mapsTheQueryAndTheView() {
        LocalDate day = LocalDate.parse("2026-12-03");

        assertThat(mapper.toQuery(day, null)).isEqualTo(new PopularBooksQuery(day, null));
        assertThat(mapper.toResponse(new PopularBookView(1L, "Dune", "Frank Herbert", 7, 2)))
                .isEqualTo(new PopularBookResponse(1L, "Dune", "Frank Herbert", 7, 2));
    }
}
