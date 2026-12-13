package com.example.library.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class MemberTypeAuditListener {

    private static final Logger log = LoggerFactory.getLogger(MemberTypeAuditListener.class);

    @EventListener
    @Order(2)
    public void onMemberTypeChanged(MemberTypeChangedEvent event) {
        log.info("Member audit: memberId={} type {} -> {}", event.memberId(), event.from(), event.to());
    }
}
