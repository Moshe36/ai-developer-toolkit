package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.rules.MemberWipLimitRuleChain;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.service.MemberWipLimitCommand;
import com.example.tasktracker.web.dto.MemberView;

@Component(Constants.BeanNames.MEMBER_WIP_LIMIT_PROCESSOR_V2)
public class MemberWipLimitChangeProcessorV2 implements Processor<MemberWipLimitCommand, MemberView> {

    private final MemberWipLimitRuleChain wipLimitRules;
    private final MemberService memberService;

    public MemberWipLimitChangeProcessorV2(MemberWipLimitRuleChain wipLimitRules, MemberService memberService) {
        this.wipLimitRules = wipLimitRules;
        this.memberService = memberService;
    }

    @Override
    public MemberView process(MemberWipLimitCommand command) {
        int wipLimit = wipLimitRules.check(command.wipLimit());
        return memberService.changeWipLimit(command.memberId(), wipLimit);
    }
}