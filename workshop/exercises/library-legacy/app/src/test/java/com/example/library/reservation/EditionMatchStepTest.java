package com.example.library.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.example.library.domain.Book;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.repository.BookRepository;

import org.junit.jupiter.api.Test;

class EditionMatchStepTest {

    private final BookRepository books = mock(BookRepository.class);
    private final EditionMatchStep step = new EditionMatchStep(books);

    private static Book book(long id, String title, String author) {
        Book book = new Book();
        book.setId(id);
        book.setTitle(title);
        book.setAuthor(author);
        return book;
    }

    @Test
    void noEditionPassesWithoutLookups() {
        ReserveCommand command = new ReserveCommand(1L, 2L);

        assertThat(step.apply(command)).isEqualTo(command);
    }

    @Test
    void sameTitleAndAuthorPasses() {
        when(books.findById(1L)).thenReturn(Optional.of(book(1, "Dune", "Frank Herbert")));
        when(books.findById(5L)).thenReturn(Optional.of(book(5, "Dune", "Frank Herbert")));
        ReserveCommand command = new ReserveCommand(1L, 2L, 5L);

        assertThat(step.apply(command)).isEqualTo(command);
    }

    @Test
    void differentAuthorIsRejectedOnEditionBookId() {
        when(books.findById(1L)).thenReturn(Optional.of(book(1, "Dune", "Frank Herbert")));
        when(books.findById(5L)).thenReturn(Optional.of(book(5, "Dune", "Someone Else")));

        assertThatThrownBy(() -> step.apply(new ReserveCommand(1L, 2L, 5L)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                    assertThat(e.getField()).isEqualTo("editionBookId");
                });
    }

    @Test
    void unknownEditionIsNotFound() {
        when(books.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> step.apply(new ReserveCommand(1L, 2L, 5L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
