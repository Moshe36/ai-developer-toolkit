package com.example.library.popular;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class PopularBooksAuditListener {

    private static final Logger log = LoggerFactory.getLogger(PopularBooksAuditListener.class);

    @EventListener
    @Order(2)
    public void onReported(PopularBooksReportedEvent event) {
        log.info("Popular books audit: {}..{} rows={}", event.range().start(), event.range().end(),
                event.rows().size());
    }
}
