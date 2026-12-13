package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class CommentsListedLogger {

    private static final Logger LOG = LoggerFactory.getLogger(CommentsListedLogger.class);

    @EventListener
    public void onCommentsListed(CommentsListedEvent event) {
        LOG.debug("Listed {} comments of task {}", event.count(), event.taskId());
    }
}
