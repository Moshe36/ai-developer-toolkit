package com.example.tasktracker.web;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.tasktracker.mapper.MemberWorkloadQueryMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.MemberWorkloadQuery;
import com.example.tasktracker.web.dto.MemberWorkloadView;

@RestController
public class MemberWorkloadController {

    private final Processor<MemberWorkloadQuery, List<MemberWorkloadView>> memberWorkloadProcessor;
    private final MemberWorkloadQueryMapper memberWorkloadQueryMapper;

    public MemberWorkloadController(Processor<MemberWorkloadQuery, List<MemberWorkloadView>> memberWorkloadProcessor,
            MemberWorkloadQueryMapper memberWorkloadQueryMapper) {
        this.memberWorkloadProcessor = memberWorkloadProcessor;
        this.memberWorkloadQueryMapper = memberWorkloadQueryMapper;
    }

    @GetMapping("/reports/member-workload")
    public List<MemberWorkloadView> memberWorkload() {
        return memberWorkloadProcessor.process(memberWorkloadQueryMapper.toQuery());
    }
}