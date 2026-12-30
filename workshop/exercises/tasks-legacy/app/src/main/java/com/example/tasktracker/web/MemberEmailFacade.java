package com.example.tasktracker.web;

import org.springframework.stereotype.Component;

import com.example.tasktracker.mapper.MemberEmailCommandMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.MemberEmailCommand;
import com.example.tasktracker.web.dto.ChangeEmailRequest;
import com.example.tasktracker.web.dto.MemberView;

@Component
public class MemberEmailFacade {

    private final Processor<MemberEmailCommand, MemberView> memberEmailProcessor;
    private final MemberEmailCommandMapper memberEmailCommandMapper;

    public MemberEmailFacade(Processor<MemberEmailCommand, MemberView> memberEmailProcessor,
            MemberEmailCommandMapper memberEmailCommandMapper) {
        this.memberEmailProcessor = memberEmailProcessor;
        this.memberEmailCommandMapper = memberEmailCommandMapper;
    }

    public MemberView changeEmail(Long memberId, ChangeEmailRequest request) {
        return memberEmailProcessor.process(memberEmailCommandMapper.toCommand(memberId, request));
    }
}
