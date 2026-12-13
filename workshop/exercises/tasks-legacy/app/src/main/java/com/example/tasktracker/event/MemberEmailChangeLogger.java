package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class MemberEmailChangeLogger {

    private static final Logger LOG = LoggerFactory.getLogger(MemberEmailChangeLogger.class);

    @Order(10)
    @EventListener
    public void onEmailChanged(MemberEmailChangedEvent event) {
        LOG.info("Member {} email changed", event.memberId());
    }
}
