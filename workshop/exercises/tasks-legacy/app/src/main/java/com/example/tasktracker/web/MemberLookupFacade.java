package com.example.tasktracker.web;

import org.springframework.stereotype.Component;

import com.example.tasktracker.mapper.MemberLookupQueryMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.MemberLookupQuery;
import com.example.tasktracker.web.dto.MemberView;

@Component
public class MemberLookupFacade {

    private final Processor<MemberLookupQuery, MemberView> memberLookupProcessor;
    private final MemberLookupQueryMapper memberLookupQueryMapper;

    public MemberLookupFacade(Processor<MemberLookupQuery, MemberView> memberLookupProcessor,
            MemberLookupQueryMapper memberLookupQueryMapper) {
        this.memberLookupProcessor = memberLookupProcessor;
        this.memberLookupQueryMapper = memberLookupQueryMapper;
    }

    public MemberView getMember(Long memberId) {
        return memberLookupProcessor.process(memberLookupQueryMapper.toQuery(memberId));
    }
}
