package com.example.tasktracker.web;

import org.springframework.stereotype.Component;

import com.example.tasktracker.mapper.MemberNameCommandMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.MemberNameCommand;
import com.example.tasktracker.web.dto.ChangeNameRequest;
import com.example.tasktracker.web.dto.MemberView;

@Component
public class MemberNameFacade {

    private final Processor<MemberNameCommand, MemberView> memberNameProcessor;
    private final MemberNameCommandMapper memberNameCommandMapper;

    public MemberNameFacade(Processor<MemberNameCommand, MemberView> memberNameProcessor,
            MemberNameCommandMapper memberNameCommandMapper) {
        this.memberNameProcessor = memberNameProcessor;
        this.memberNameCommandMapper = memberNameCommandMapper;
    }

    public MemberView changeName(Long memberId, ChangeNameRequest request) {
        return memberNameProcessor.process(memberNameCommandMapper.toCommand(memberId, request));
    }
}