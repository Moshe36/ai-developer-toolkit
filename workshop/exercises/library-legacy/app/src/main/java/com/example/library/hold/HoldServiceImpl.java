package com.example.library.hold;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.event.HoldPlacedEvent;
import com.example.library.lending.LendingRulesProperties;
import com.example.library.service.BookService;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HoldServiceImpl implements HoldService {

    private final BookService bookService;
    private final HoldCandidateSelector selector;
    private final LendingRulesProperties properties;
    private final ApplicationEventPublisher events;

    public HoldServiceImpl(BookService bookService, HoldCandidateSelector selector,
            LendingRulesProperties properties, ApplicationEventPublisher events) {
        this.bookService = bookService;
        this.selector = selector;
        this.properties = properties;
        this.events = events;
    }

    @Override
    @Transactional
    public boolean placeHold(Copy copy, Instant now) {
        Long bookId = copy.getBook().getId();
        bookService.getForUpdate(bookId);
        Optional<Long> next = selector.nextMemberFor(bookId);
        if (next.isEmpty()) {
            return false;
        }
        Instant expiresAt = now.truncatedTo(ChronoUnit.SECONDS).plus(properties.getHold().getDays(), ChronoUnit.DAYS);
        copy.setStatus(CopyStatus.HELD);
        copy.setHeldForMemberId(next.get());
        copy.setHoldExpiresAt(expiresAt);
        events.publishEvent(new HoldPlacedEvent(copy.getId(), bookId, next.get(), expiresAt));
        return true;
    }

    @Override
    @Transactional
    public void release(Copy copy, Instant now) {
        clear(copy);
        if (!placeHold(copy, now)) {
            copy.setStatus(CopyStatus.AVAILABLE);
        }
    }

    @Override
    public void clear(Copy copy) {
        copy.setHeldForMemberId(null);
        copy.setHoldExpiresAt(null);
    }
}
