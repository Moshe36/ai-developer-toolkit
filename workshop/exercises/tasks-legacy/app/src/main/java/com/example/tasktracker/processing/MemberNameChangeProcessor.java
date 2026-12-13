package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.MemberNameCommand;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

@Component(Constants.BeanNames.MEMBER_NAME_PROCESSOR)
public class MemberNameChangeProcessor implements Processor<MemberNameCommand, MemberView> {

    private final MemberService memberService;

    public MemberNameChangeProcessor(MemberService memberService) {
        this.memberService = memberService;
    }

    @Override
    public MemberView process(MemberNameCommand command) {
        return memberService.changeName(command.memberId(), command.name());
    }
}
