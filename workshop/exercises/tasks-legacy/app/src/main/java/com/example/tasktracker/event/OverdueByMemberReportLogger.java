package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class OverdueByMemberReportLogger {

    private static final Logger LOG = LoggerFactory.getLogger(OverdueByMemberReportLogger.class);

    @EventListener
    public void onReported(OverdueByMemberReportedEvent event) {
        LOG.debug("Overdue by member report covered {} member(s) with {} overdue task(s), {} unassigned",
                event.memberCount(), event.overdueTasks(), event.unassignedOverdue());
    }
}
