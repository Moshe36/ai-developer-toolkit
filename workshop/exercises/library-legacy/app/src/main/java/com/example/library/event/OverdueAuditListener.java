package com.example.library.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class OverdueAuditListener {

    private static final Logger log = LoggerFactory.getLogger(OverdueAuditListener.class);

    @EventListener
    @Order(1)
    public void onOverdueReport(OverdueReportEvent event) {
        log.info("Overdue audit: entries={} reportedAt={}", event.entryCount(), event.reportedAt());
    }
}
