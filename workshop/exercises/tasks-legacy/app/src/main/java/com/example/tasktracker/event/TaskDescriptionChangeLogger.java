package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskDescriptionChangeLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskDescriptionChangeLogger.class);

    @EventListener
    public void onDescriptionChanged(TaskDescriptionChangedEvent event) {
        LOG.info("Task {} description changed (before: {}, after: {})", event.taskId(), event.hadDescription(),
                event.hasDescription());
    }
}