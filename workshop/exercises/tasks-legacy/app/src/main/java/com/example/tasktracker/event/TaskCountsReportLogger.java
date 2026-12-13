package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TaskCountsReportLogger {

    private static final Logger LOG = LoggerFactory.getLogger(TaskCountsReportLogger.class);

    @EventListener
    public void onReported(TaskCountsReportedEvent event) {
        LOG.debug("Task counts report {} covered {} task(s)", event.query(), event.totalTasks());
    }
}
