package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskTitleChangeLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskTitleChangeLogger.class);

    @EventListener
    public void onTitleChanged(TaskTitleChangedEvent event) {
        LOG.info("Task {} retitled", event.taskId());
    }
}
