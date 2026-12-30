package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskCreatedLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskCreatedLogger.class);

    @EventListener
    public void onCreated(TaskCreatedEvent event) {
        LOG.info("Task {} created (with description: {}, with due date: {})", event.taskId(), event.hasDescription(),
                event.hasDueDate());
    }
}