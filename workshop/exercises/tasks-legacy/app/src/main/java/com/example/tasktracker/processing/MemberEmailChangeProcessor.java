package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.MemberEmailCommand;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

@Component(Constants.BeanNames.MEMBER_EMAIL_PROCESSOR)
public class MemberEmailChangeProcessor implements Processor<MemberEmailCommand, MemberView> {

    private final MemberService memberService;

    public MemberEmailChangeProcessor(MemberService memberService) {
        this.memberService = memberService;
    }

    @Override
    public MemberView process(MemberEmailCommand command) {
        return memberService.changeEmail(command.memberId(), command.email());
    }
}
