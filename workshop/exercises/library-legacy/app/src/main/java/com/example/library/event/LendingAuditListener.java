package com.example.library.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class LendingAuditListener {

    private static final Logger log = LoggerFactory.getLogger(LendingAuditListener.class);

    @EventListener
    @Order(2)
    public void onLendingEvent(LendingEvent event) {
        log.info("Lending audit: action={} copyId={} memberId={} dueAt={}", event.action(), event.copyId(),
                event.memberId(), event.dueAt());
    }
}
