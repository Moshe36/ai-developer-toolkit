package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.MemberWorkload;
import com.example.tasktracker.web.dto.MemberWorkloadView;

@Component
public class MemberWorkloadMapper {

    public MemberWorkloadView toView(MemberWorkload workload) {
        if (workload == null) {
            return null;
        }
        return new MemberWorkloadView(workload.getMemberId(), workload.getName(), workload.getOpen(),
                workload.getDone());
    }
}
