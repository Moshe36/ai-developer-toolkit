package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.rules.MemberEmailRuleChain;
import com.example.tasktracker.service.MemberEmailCommand;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

@Component(Constants.BeanNames.MEMBER_EMAIL_PROCESSOR_V2)
public class MemberEmailChangeProcessorV2 implements Processor<MemberEmailCommand, MemberView> {

    private final MemberEmailRuleChain emailRules;
    private final MemberService memberService;

    public MemberEmailChangeProcessorV2(MemberEmailRuleChain emailRules, MemberService memberService) {
        this.emailRules = emailRules;
        this.memberService = memberService;
    }

    @Override
    public MemberView process(MemberEmailCommand command) {
        String email = emailRules.check(command.email());
        return memberService.changeEmail(command.memberId(), email);
    }
}
