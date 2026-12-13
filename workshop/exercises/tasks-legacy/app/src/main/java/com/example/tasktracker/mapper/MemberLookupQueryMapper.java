package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.MemberLookupQuery;

@Component
public class MemberLookupQueryMapper {

    public MemberLookupQuery toQuery(Long memberId) {
        return new MemberLookupQuery(memberId);
    }
}
