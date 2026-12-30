package com.example.tasktracker.web;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.example.tasktracker.mapper.MemberWipLimitCommandMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.MemberWipLimitCommand;
import com.example.tasktracker.web.dto.ChangeWipLimitRequest;
import com.example.tasktracker.web.dto.MemberView;

@RestController
public class MemberWipLimitController {

    private final Processor<MemberWipLimitCommand, MemberView> memberWipLimitProcessor;
    private final MemberWipLimitCommandMapper memberWipLimitCommandMapper;

    public MemberWipLimitController(Processor<MemberWipLimitCommand, MemberView> memberWipLimitProcessor,
            MemberWipLimitCommandMapper memberWipLimitCommandMapper) {
        this.memberWipLimitProcessor = memberWipLimitProcessor;
        this.memberWipLimitCommandMapper = memberWipLimitCommandMapper;
    }

    @PutMapping("/members/{id}/wip-limit")
    public MemberView changeWipLimit(@PathVariable Long id, @RequestBody ChangeWipLimitRequest request) {
        return memberWipLimitProcessor.process(memberWipLimitCommandMapper.toCommand(id, request));
    }
}