package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.service.MemberWipLimitCommand;
import com.example.tasktracker.web.dto.MemberView;

@Component(Constants.BeanNames.MEMBER_WIP_LIMIT_PROCESSOR)
public class MemberWipLimitChangeProcessor implements Processor<MemberWipLimitCommand, MemberView> {

    private final MemberService memberService;

    public MemberWipLimitChangeProcessor(MemberService memberService) {
        this.memberService = memberService;
    }

    @Override
    public MemberView process(MemberWipLimitCommand command) {
        return memberService.changeWipLimit(command.memberId(), command.wipLimit());
    }
}