package com.example.tasktracker.processing;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.OverdueByMemberReportedEvent;
import com.example.tasktracker.service.OverdueByMemberQuery;
import com.example.tasktracker.service.OverdueReportService;
import com.example.tasktracker.web.dto.MemberOverdueView;
import com.example.tasktracker.web.dto.OverdueByMemberView;

@Component(Constants.BeanNames.OVERDUE_BY_MEMBER_PROCESSOR)
public class OverdueByMemberProcessor extends AbstractNamedProcessor<OverdueByMemberQuery, OverdueByMemberView> {

    private final OverdueReportService reportService;
    private final ApplicationEventPublisher events;

    public OverdueByMemberProcessor(OverdueReportService reportService, ApplicationEventPublisher events) {
        super(Constants.Operations.OVERDUE_BY_MEMBER_REPORT);
        this.reportService = reportService;
        this.events = events;
    }

    @Override
    protected OverdueByMemberView execute(OverdueByMemberQuery query) {
        OverdueByMemberView report = reportService.overdueByMember(query);
        long memberOverdue = report.members().stream().mapToLong(MemberOverdueView::overdue).sum();
        events.publishEvent(new OverdueByMemberReportedEvent(report.members().size(),
                memberOverdue + report.unassignedOverdue(), report.unassignedOverdue()));
        return report;
    }
}
