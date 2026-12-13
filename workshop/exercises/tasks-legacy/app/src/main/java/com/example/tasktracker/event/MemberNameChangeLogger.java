package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class MemberNameChangeLogger {

    private static final Logger LOG = LoggerFactory.getLogger(MemberNameChangeLogger.class);

    @Order(10)
    @EventListener
    public void onNameChanged(MemberNameChangedEvent event) {
        LOG.info("Member {} name changed", event.memberId());
    }
}
