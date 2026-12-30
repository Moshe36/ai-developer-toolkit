package com.example.library.pickup;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class HeldCopiesAuditListener {

    private static final Logger log = LoggerFactory.getLogger(HeldCopiesAuditListener.class);

    @EventListener
    @Order(2)
    public void onHeldCopiesReport(HeldCopiesReportedEvent event) {
        log.info("Pickup audit: entries={} reportedAt={}", event.entryCount(), event.reportedAt());
    }
}
