package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskCompletedLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskCompletedLogger.class);

    @EventListener
    public void onCompleted(TaskCompletedEvent event) {
        LOG.info("Task {} completed at {}", event.taskId(), event.completedAt());
    }
}
