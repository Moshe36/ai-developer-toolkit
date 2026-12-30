package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.MemberNameCommand;
import com.example.tasktracker.web.dto.ChangeNameRequest;

@Component
public class MemberNameCommandMapper {

    public MemberNameCommand toCommand(Long memberId, ChangeNameRequest request) {
        return new MemberNameCommand(memberId, request.name());
    }
}
