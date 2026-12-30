package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskStatusChangeLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskStatusChangeLogger.class);

    @EventListener
    public void onStatusChanged(TaskStatusChangedEvent event) {
        LOG.info("Task {} moved from {} to {}", event.taskId(), event.from(), event.to());
    }
}
