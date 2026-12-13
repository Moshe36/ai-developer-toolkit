package com.example.library.service;

import java.time.Clock;
import java.util.List;

import com.example.library.domain.Book;
import com.example.library.event.BookCreatedEvent;
import com.example.library.event.BookRemovedEvent;
import com.example.library.event.BookUpdatedEvent;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.lending.Processor;
import com.example.library.repository.BookRepository;
import com.example.library.search.BookSearchCriteria;
import com.example.library.search.SearchPatternUtils;
import com.example.library.service.creation.BookCreationChainFactory;
import com.example.library.service.creation.IsbnUniquenessStep;
import com.example.library.service.removal.BookRemovalRule;
import com.example.library.service.removal.NoCopiesRemovalRule;
import com.example.library.service.update.BookUpdateChainFactory;
import com.example.library.service.update.BookUpdateCommand;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookServiceImpl extends AbstractBaseEntityServiceImpl<Book, Long> implements BookService {

    private final BookRepository bookRepository;
    private final Processor<Book, Book> creationChain;
    private final Processor<BookUpdateCommand, BookUpdateCommand> updateChain;
    private final List<BookRemovalRule> removalRules;
    private final ApplicationEventPublisher events;

    public BookServiceImpl(BookRepository repository, Clock clock, ApplicationEventPublisher events,
            List<BookRemovalRule> removalRules) {
        super(repository, "Book");
        this.bookRepository = repository;
        this.creationChain = BookCreationChainFactory.create(repository, clock);
        this.updateChain = BookUpdateChainFactory.create(repository, clock);
        this.removalRules = List.copyOf(removalRules);
        this.events = events;
    }

    @Override
    @Transactional
    public Book create(Book book) {
        Book checked = creationChain.process(book);
        Book saved;
        try {
            saved = bookRepository.saveAndFlush(checked);
        } catch (DataIntegrityViolationException e) {
            if (checked.getIsbn() == null) {
                throw e;
            }
            // a concurrent request registered the same ISBN between the check and the insert
            throw IsbnUniquenessStep.alreadyUsed();
        }
        events.publishEvent(new BookCreatedEvent(saved.getId(), saved.getIsbn(), saved.getPublicationYear()));
        return saved;
    }

    @Override
    @Transactional
    public Book update(Long bookId, Book changes) {
        Book existing = getRequired(bookId);
        Book validated = updateChain.process(new BookUpdateCommand(bookId, changes)).changes();
        existing.setTitle(validated.getTitle());
        existing.setAuthor(validated.getAuthor());
        existing.setIsbn(validated.getIsbn());
        existing.setPublicationYear(validated.getPublicationYear());
        Book saved;
        try {
            saved = bookRepository.saveAndFlush(existing);
        } catch (DataIntegrityViolationException e) {
            if (existing.getIsbn() == null) {
                throw e;
            }
            // a concurrent request registered the same ISBN between the check and the update
            throw IsbnUniquenessStep.alreadyUsed();
        }
        events.publishEvent(new BookUpdatedEvent(saved.getId(), saved.getIsbn(), saved.getPublicationYear()));
        return saved;
    }

    @Override
    @Transactional
    public void remove(Long bookId) {
        Book book = getRequired(bookId);
        removalRules.forEach(rule -> rule.verify(book));
        try {
            bookRepository.delete(book);
            bookRepository.flush();
        } catch (DataIntegrityViolationException e) {
            // a copy was added between the check and the delete; copies are the only rows that reference a book
            throw NoCopiesRemovalRule.hasCopies();
        }
        events.publishEvent(new BookRemovedEvent(bookId));
    }

    @Override
    @Transactional
    public Book getForShare(Long bookId) {
        return bookRepository.findByIdForShare(bookId)
                .orElseThrow(() -> new ResourceNotFoundException(entityName(), bookId));
    }

    @Override
    @Transactional
    public Book getForUpdate(Long bookId) {
        return bookRepository.findByIdForUpdate(bookId)
                .orElseThrow(() -> new ResourceNotFoundException(entityName(), bookId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Book> search(BookSearchCriteria criteria) {
        if (criteria == null || criteria.isEmpty()) {
            return bookRepository.findAllByOrderByIdAsc();
        }
        String pattern = "%" + SearchPatternUtils.escapeLikeWildcards(criteria.term()) + "%";
        return bookRepository.searchByTitleOrAuthor(pattern);
    }
}
