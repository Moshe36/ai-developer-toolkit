package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.MemberEmailCommand;
import com.example.tasktracker.web.dto.ChangeEmailRequest;

@Component
public class MemberEmailCommandMapper {

    public MemberEmailCommand toCommand(Long memberId, ChangeEmailRequest request) {
        return new MemberEmailCommand(memberId, request.email());
    }
}
