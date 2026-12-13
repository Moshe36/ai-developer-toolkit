package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.rules.MemberNameRuleChain;
import com.example.tasktracker.service.MemberNameCommand;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

@Component(Constants.BeanNames.MEMBER_NAME_PROCESSOR_V2)
public class MemberNameChangeProcessorV2 implements Processor<MemberNameCommand, MemberView> {

    private final MemberNameRuleChain nameRules;
    private final MemberService memberService;

    public MemberNameChangeProcessorV2(MemberNameRuleChain nameRules, MemberService memberService) {
        this.nameRules = nameRules;
        this.memberService = memberService;
    }

    @Override
    public MemberView process(MemberNameCommand command) {
        String name = nameRules.check(command.name());
        return memberService.changeName(command.memberId(), name);
    }
}