package com.example.library.service.creation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.example.library.domain.Book;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.repository.BookRepository;

import org.junit.jupiter.api.Test;

class BookCreationChainTest {

    private final BookRepository repository = mock(BookRepository.class);
    private final BookCreationChain chain = BookCreationChainFactory.create(repository,
            Clock.fixed(Instant.parse("2026-12-03T08:51:55Z"), ZoneOffset.UTC));

    private Book book(String isbn, Integer year) {
        Book book = new Book();
        book.setTitle("T");
        book.setAuthor("A");
        book.setIsbn(isbn);
        book.setPublicationYear(year);
        return book;
    }

    @Test
    void normalizesIsbnAndPassesValidBook() {
        Book result = chain.process(book("0-306-40615-2", 2026));

        assertThat(result.getIsbn()).isEqualTo("0306406152");
    }

    @Test
    void yearIsCheckedBeforeIsbn() {
        assertThatThrownBy(() -> chain.process(book("bad", 2027)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getField()).isEqualTo("publicationYear"));
    }

    @Test
    void duplicateIsbnStopsTheChain() {
        when(repository.existsByIsbn("0306406152")).thenReturn(true);

        assertThatThrownBy(() -> chain.process(book("0306406152", null)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ISBN_ALREADY_USED));
    }
}
