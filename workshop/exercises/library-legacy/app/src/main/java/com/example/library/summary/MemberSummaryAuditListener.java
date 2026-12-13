package com.example.library.summary;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class MemberSummaryAuditListener {

    private static final Logger log = LoggerFactory.getLogger(MemberSummaryAuditListener.class);

    @EventListener
    @Order(2)
    public void onSummaryComputed(MemberSummaryComputedEvent event) {
        log.info("Member summary audit: memberId={} onLoan={} overdue={} remaining={}", event.memberId(),
                event.copiesOnLoan(), event.overdueCopies(), event.loansRemaining());
    }
}
