package com.example.tasktracker.processing;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.MemberFetchedEvent;
import com.example.tasktracker.rules.MemberLookupRuleChain;
import com.example.tasktracker.service.MemberLookupQuery;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

@Component(Constants.BeanNames.MEMBER_LOOKUP_PROCESSOR_V2)
public class MemberLookupProcessorV2 implements Processor<MemberLookupQuery, MemberView> {

    private final ApplicationEventPublisher events;
    private final MemberLookupRuleChain lookupRules;
    private final MemberService memberService;

    public MemberLookupProcessorV2(ApplicationEventPublisher events, MemberLookupRuleChain lookupRules,
            MemberService memberService) {
        this.events = events;
        this.lookupRules = lookupRules;
        this.memberService = memberService;
    }

    @Override
    public MemberView process(MemberLookupQuery query) {
        MemberView found = memberService.get(lookupRules.check(query).memberId());
        events.publishEvent(new MemberFetchedEvent(found.id()));
        return found;
    }
}
