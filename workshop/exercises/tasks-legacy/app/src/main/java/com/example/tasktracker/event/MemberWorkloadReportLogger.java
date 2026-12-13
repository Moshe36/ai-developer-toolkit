package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class MemberWorkloadReportLogger {

    private static final Logger LOG = LoggerFactory.getLogger(MemberWorkloadReportLogger.class);

    @EventListener
    public void onReported(MemberWorkloadReportedEvent event) {
        LOG.debug("Member workload report covered {} member(s) with {} open task(s)", event.memberCount(),
                event.openTasks());
    }
}