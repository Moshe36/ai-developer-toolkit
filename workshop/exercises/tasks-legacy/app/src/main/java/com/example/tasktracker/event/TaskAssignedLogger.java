package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskAssignedLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskAssignedLogger.class);

    @EventListener
    public void onAssigned(TaskAssignedEvent event) {
        LOG.info("Task {} assigned to member {} (previously {})", event.taskId(), event.assigneeId(),
                event.previousAssigneeId());
    }
}
