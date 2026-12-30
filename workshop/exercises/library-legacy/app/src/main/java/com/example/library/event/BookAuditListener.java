package com.example.library.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class BookAuditListener {

    private static final Logger log = LoggerFactory.getLogger(BookAuditListener.class);

    @EventListener
    public void onBookCreated(BookCreatedEvent event) {
        log.info("Book audit: bookId={} isbn={} publicationYear={}", event.bookId(), event.isbn(),
                event.publicationYear());
    }

    @EventListener
    public void onBookUpdated(BookUpdatedEvent event) {
        log.info("Book audit: bookId={} updated isbn={} publicationYear={}", event.bookId(), event.isbn(),
                event.publicationYear());
    }

    @EventListener
    public void onBookRemoved(BookRemovedEvent event) {
        log.info("Book audit: bookId={} removed", event.bookId());
    }
}
