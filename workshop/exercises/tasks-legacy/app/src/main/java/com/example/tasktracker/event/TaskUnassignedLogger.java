package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskUnassignedLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskUnassignedLogger.class);

    @EventListener
    public void onUnassigned(TaskUnassignedEvent event) {
        LOG.info("Task {} released by member {}", event.taskId(), event.previousAssigneeId());
    }
}
