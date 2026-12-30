package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskPriorityChangeLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskPriorityChangeLogger.class);

    @EventListener
    public void onPriorityChanged(TaskPriorityChangedEvent event) {
        LOG.info("Task {} priority changed from {} to {}", event.taskId(), event.previous(), event.current());
    }
}