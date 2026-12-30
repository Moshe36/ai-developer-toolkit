package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class MemberWipLimitChangeLogger {

    private static final Logger LOG = LoggerFactory.getLogger(MemberWipLimitChangeLogger.class);

    @Order(10)
    @EventListener
    public void onWipLimitChanged(MemberWipLimitChangedEvent event) {
        LOG.info("Member {} WIP limit changed from {} to {}", event.memberId(), event.previousLimit(),
                event.newLimit());
    }
}