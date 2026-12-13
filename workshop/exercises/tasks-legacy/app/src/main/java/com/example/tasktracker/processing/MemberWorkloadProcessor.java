package com.example.tasktracker.processing;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.MemberWorkloadReportedEvent;
import com.example.tasktracker.service.MemberWorkloadQuery;
import com.example.tasktracker.service.MemberWorkloadService;
import com.example.tasktracker.web.dto.MemberWorkloadView;

@Component(Constants.BeanNames.MEMBER_WORKLOAD_PROCESSOR)
public class MemberWorkloadProcessor implements Processor<MemberWorkloadQuery, List<MemberWorkloadView>> {

    private final MemberWorkloadService workloadService;
    private final ApplicationEventPublisher events;

    public MemberWorkloadProcessor(MemberWorkloadService workloadService, ApplicationEventPublisher events) {
        this.workloadService = workloadService;
        this.events = events;
    }

    @Override
    public List<MemberWorkloadView> process(MemberWorkloadQuery query) {
        List<MemberWorkloadView> report = workloadService.memberWorkload(query);
        long open = report.stream().mapToLong(MemberWorkloadView::open).sum();
        events.publishEvent(new MemberWorkloadReportedEvent(report.size(), open));
        return report;
    }
}