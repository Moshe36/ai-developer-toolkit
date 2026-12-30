package com.example.library.damaged;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class DamagedCopiesAuditListener {

    private static final Logger log = LoggerFactory.getLogger(DamagedCopiesAuditListener.class);

    @EventListener
    @Order(2)
    public void onDamagedCopiesReport(DamagedCopiesReportedEvent event) {
        log.info("Damaged copies audit: copies={} reportedAt={}", event.copyCount(), event.reportedAt());
    }
}