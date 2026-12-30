package com.example.library.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class HoldAuditListener {

    private static final Logger log = LoggerFactory.getLogger(HoldAuditListener.class);

    @EventListener
    @Order(2)
    public void onHoldPlaced(HoldPlacedEvent event) {
        log.info("Hold audit: placed copyId={} bookId={} memberId={} expiresAt={}", event.copyId(), event.bookId(),
                event.memberId(), event.expiresAt());
    }

    @EventListener
    @Order(2)
    public void onHoldExpired(HoldExpiredEvent event) {
        log.info("Hold audit: expired copyId={} bookId={} memberId={} expiresAt={}", event.copyId(), event.bookId(),
                event.memberId(), event.expiresAt());
    }

    @EventListener
    @Order(2)
    public void onHoldFulfilled(HoldFulfilledEvent event) {
        log.info("Hold audit: fulfilled copyId={} bookId={} memberId={}", event.copyId(), event.bookId(),
                event.memberId());
    }
}
