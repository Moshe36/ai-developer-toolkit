package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskDueDateChangeLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskDueDateChangeLogger.class);

    @EventListener
    public void onDueDateChanged(TaskDueDateChangedEvent event) {
        LOG.info("Task {} due date changed from {} to {}", event.taskId(), event.previousDueDate(),
                event.newDueDate());
    }
}
