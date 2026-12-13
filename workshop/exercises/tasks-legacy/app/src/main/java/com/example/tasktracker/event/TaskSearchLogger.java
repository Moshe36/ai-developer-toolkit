package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskSearchLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskSearchLogger.class);

    @EventListener
    public void onSearched(TaskSearchedEvent event) {
        LOG.debug("Task search {} returned {} task(s)", event.filter(), event.resultCount());
    }
}
