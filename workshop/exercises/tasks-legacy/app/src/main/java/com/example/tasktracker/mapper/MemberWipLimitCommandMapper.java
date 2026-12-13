package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.MemberWipLimitCommand;
import com.example.tasktracker.service.MemberWipLimitValidator;
import com.example.tasktracker.web.dto.ChangeWipLimitRequest;

@Component
public class MemberWipLimitCommandMapper {

    public MemberWipLimitCommand toCommand(Long memberId, ChangeWipLimitRequest request) {
        return new MemberWipLimitCommand(memberId, MemberWipLimitValidator.parse(request.wipLimit()));
    }
}