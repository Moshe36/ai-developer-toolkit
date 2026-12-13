package com.example.library.membership;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class MembershipExpiryAuditListener {

    private static final Logger log = LoggerFactory.getLogger(MembershipExpiryAuditListener.class);

    @EventListener
    @Order(2)
    public void onExpiryChanged(MembershipExpiryChangedEvent event) {
        log.info("Membership audit: memberId={} expiry {} -> {}", event.memberId(), event.from(), event.to());
    }
}
