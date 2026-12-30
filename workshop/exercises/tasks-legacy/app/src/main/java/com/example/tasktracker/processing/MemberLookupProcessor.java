package com.example.tasktracker.processing;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.MemberFetchedEvent;
import com.example.tasktracker.service.MemberLookupQuery;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

@Component(Constants.BeanNames.MEMBER_LOOKUP_PROCESSOR)
public class MemberLookupProcessor implements Processor<MemberLookupQuery, MemberView> {

    private final MemberService memberService;
    private final ApplicationEventPublisher events;

    public MemberLookupProcessor(MemberService memberService, ApplicationEventPublisher events) {
        this.memberService = memberService;
        this.events = events;
    }

    @Override
    public MemberView process(MemberLookupQuery query) {
        MemberView view = memberService.get(query.memberId());
        events.publishEvent(new MemberFetchedEvent(view.id()));
        return view;
    }
}
