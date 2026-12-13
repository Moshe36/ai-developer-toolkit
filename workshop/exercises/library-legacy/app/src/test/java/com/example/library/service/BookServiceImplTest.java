package com.example.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.example.library.domain.Book;
import com.example.library.event.BookCreatedEvent;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.repository.BookRepository;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

class BookServiceImplTest {

    private final BookRepository repository = mock(BookRepository.class);
    private final com.example.library.repository.CopyRepository copyRepository =
            mock(com.example.library.repository.CopyRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-03T08:51:55Z"), ZoneOffset.UTC);
    private final BookServiceImpl service = new BookServiceImpl(repository, clock, events,
            java.util.List.of(new com.example.library.service.removal.NoCopiesRemovalRule(copyRepository)));

    private Book book(String isbn, Integer year) {
        Book book = new Book();
        book.setTitle("Dune");
        book.setAuthor("Frank Herbert");
        book.setIsbn(isbn);
        book.setPublicationYear(year);
        return book;
    }

    @Test
    void isbnIsNormalizedAndEventPublished() {
        when(repository.saveAndFlush(any(Book.class))).thenAnswer(i -> i.getArgument(0));

        Book saved = service.create(book("978-0-306-40615-7", 1965));

        assertThat(saved.getIsbn()).isEqualTo("9780306406157");
        verify(events).publishEvent(any(BookCreatedEvent.class));
    }

    @Test
    void invalidIsbnAndFutureYearAreRejected() {
        assertThatThrownBy(() -> service.create(book("123", null)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                    assertThat(e.getField()).isEqualTo("isbn");
                });
        assertThatThrownBy(() -> service.create(book(null, 2027)))
                .isInstanceOfSatisfying(LibraryException.class, e -> assertThat(e.getField()).isEqualTo("publicationYear"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void duplicateIsbnIsConflict() {
        when(repository.existsByIsbn("9780306406157")).thenReturn(true);

        assertThatThrownBy(() -> service.create(book("9780306406157", null)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ISBN_ALREADY_USED));
    }

    @Test
    void searchWithoutTermListsEverything() {
        when(repository.findAllByOrderByIdAsc()).thenReturn(java.util.List.of(book(null, null)));

        assertThat(service.search(com.example.library.search.BookSearchCriteria.none())).hasSize(1);
        verify(repository, never()).searchByTitleOrAuthor(any());
    }

    @Test
    void searchWrapsEscapedTermInContainsPattern() {
        when(repository.searchByTitleOrAuthor("%50!%%")).thenReturn(java.util.List.of(book(null, null)));

        assertThat(service.search(com.example.library.search.BookSearchCriteria.of("50%"))).hasSize(1);
    }

    @Test
    void concurrentDuplicateIsbnIsAlsoConflict() {
        when(repository.saveAndFlush(any(Book.class))).thenThrow(new DataIntegrityViolationException("dup"));

        assertThatThrownBy(() -> service.create(book("9780306406157", null)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ISBN_ALREADY_USED));
    }

    @Test
    void updateKeepsOwnIsbnAndReplacesFields() {
        Book existing = book("9780306406157", 1965);
        existing.setId(7L);
        when(repository.findById(7L)).thenReturn(java.util.Optional.of(existing));
        when(repository.saveAndFlush(any(Book.class))).thenAnswer(i -> i.getArgument(0));

        Book changes = book("978-0-306-40615-7", null);
        changes.setTitle("Dune Messiah");
        Book saved = service.update(7L, changes);

        assertThat(saved.getId()).isEqualTo(7L);
        assertThat(saved.getTitle()).isEqualTo("Dune Messiah");
        assertThat(saved.getIsbn()).isEqualTo("9780306406157");
        assertThat(saved.getPublicationYear()).isNull();
        verify(events).publishEvent(any(com.example.library.event.BookUpdatedEvent.class));
    }

    @Test
    void updateToIsbnOfAnotherBookIsConflictAndLeavesBookUntouched() {
        Book existing = book("9780306406157", 1965);
        when(repository.findById(7L)).thenReturn(java.util.Optional.of(existing));
        when(repository.existsByIsbnAndIdNot("0306406152", 7L)).thenReturn(true);

        assertThatThrownBy(() -> service.update(7L, book("0-306-40615-2", 1970)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.ISBN_ALREADY_USED);
                    assertThat(e.getField()).isEqualTo("isbn");
                });
        assertThat(existing.getIsbn()).isEqualTo("9780306406157");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateOfMissingBookIsNotFound() {
        assertThatThrownBy(() -> service.update(9L, book(null, null)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    @Test
    void removeWithCopiesIsConflict() {
        Book existing = book(null, null);
        existing.setId(3L);
        when(repository.findById(3L)).thenReturn(java.util.Optional.of(existing));
        when(copyRepository.existsByBookId(3L)).thenReturn(true);

        assertThatThrownBy(() -> service.remove(3L))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.BOOK_HAS_COPIES));
        verify(repository, never()).delete(any());
    }

    @Test
    void removeWithoutCopiesDeletesAndPublishesEvent() {
        Book existing = book(null, null);
        existing.setId(3L);
        when(repository.findById(3L)).thenReturn(java.util.Optional.of(existing));

        service.remove(3L);

        verify(repository).delete(existing);
        verify(events).publishEvent(any(com.example.library.event.BookRemovedEvent.class));
    }
}

