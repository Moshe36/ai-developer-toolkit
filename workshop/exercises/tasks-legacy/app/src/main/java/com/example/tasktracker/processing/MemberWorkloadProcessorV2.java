package com.example.tasktracker.processing;

import java.util.List;
import java.util.Objects;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.MemberWorkloadReportedEvent;
import com.example.tasktracker.service.MemberWorkloadQuery;
import com.example.tasktracker.service.MemberWorkloadService;
import com.example.tasktracker.web.dto.MemberWorkloadView;

@Component(Constants.BeanNames.MEMBER_WORKLOAD_PROCESSOR_V2)
public class MemberWorkloadProcessorV2 implements Processor<MemberWorkloadQuery, List<MemberWorkloadView>> {

    private final ApplicationEventPublisher events;
    private final MemberWorkloadService workloadService;

    public MemberWorkloadProcessorV2(ApplicationEventPublisher events, MemberWorkloadService workloadService) {
        this.events = events;
        this.workloadService = workloadService;
    }

    @Override
    public List<MemberWorkloadView> process(MemberWorkloadQuery query) {
        List<MemberWorkloadView> report = workloadService.memberWorkload(Objects.requireNonNull(query, "query"));
        long openTasks = 0;
        for (MemberWorkloadView row : report) {
            openTasks += row.open();
        }
        events.publishEvent(new MemberWorkloadReportedEvent(report.size(), openTasks));
        return report;
    }
}