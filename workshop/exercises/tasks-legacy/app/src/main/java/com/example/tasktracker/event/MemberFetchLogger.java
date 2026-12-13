package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class MemberFetchLogger {

    private static final Logger LOG = LoggerFactory.getLogger(MemberFetchLogger.class);

    @EventListener
    public void onFetched(MemberFetchedEvent event) {
        LOG.debug("Member {} was fetched", event.memberId());
    }
}
