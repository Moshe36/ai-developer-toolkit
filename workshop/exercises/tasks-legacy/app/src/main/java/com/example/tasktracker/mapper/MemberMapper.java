package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.web.dto.MemberView;

@Component
public class MemberMapper {

    public MemberView toView(Member member) {
        if (member == null) {
            return null;
        }
        return new MemberView(member.getId(), member.getName(), member.getEmail(), member.getWipLimit());
    }
}
