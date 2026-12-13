package com.example.tasktracker.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.mapper.OverdueByMemberQueryMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.OverdueByMemberQuery;
import com.example.tasktracker.web.dto.OverdueByMemberView;

@RestController
public class OverdueByMemberController {

    private final Processor<OverdueByMemberQuery, OverdueByMemberView> overdueByMemberProcessor;
    private final OverdueByMemberQueryMapper queryMapper;

    public OverdueByMemberController(Processor<OverdueByMemberQuery, OverdueByMemberView> overdueByMemberProcessor,
            OverdueByMemberQueryMapper queryMapper) {
        this.overdueByMemberProcessor = overdueByMemberProcessor;
        this.queryMapper = queryMapper;
    }

    @GetMapping(Constants.Routes.OVERDUE_BY_MEMBER_REPORT)
    public OverdueByMemberView overdueByMember() {
        return overdueByMemberProcessor.process(queryMapper.toQuery());
    }
}
