package com.example.library.popular;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PopularBookViewBuilderTest {

    @Test
    void buildsAViewFromTheFieldsOrFromACountRow() {
        assertThat(PopularBookViewBuilder.aView().bookId(1L).title("Dune").author("Frank Herbert").loanCount(7)
                .reservationsWaiting(2).build()).isEqualTo(new PopularBookView(1L, "Dune", "Frank Herbert", 7, 2));
        assertThat(PopularBookViewBuilder.from(new PopularBookLoanCount(2L, "Emma", "Jane Austen", 4)).build())
                .isEqualTo(new PopularBookView(2L, "Emma", "Jane Austen", 4, 0));
    }
}
