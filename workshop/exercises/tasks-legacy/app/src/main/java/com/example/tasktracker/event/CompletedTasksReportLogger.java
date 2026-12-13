package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class CompletedTasksReportLogger {

    private static final Logger LOG = LoggerFactory.getLogger(CompletedTasksReportLogger.class);

    @EventListener
    public void onReported(CompletedTasksReportedEvent event) {
        LOG.debug("Completed tasks report {} counted {} task(s)", event.query(), event.totalCompleted());
    }
}
