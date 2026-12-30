package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.rules.MemberEmailNotBlankRule;
import com.example.tasktracker.rules.MemberEmailRuleChain;
import com.example.tasktracker.service.MemberEmailCommand;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

class MemberEmailChangeProcessorV2Test {

    private final MemberService memberService = mock(MemberService.class);
    private final MemberEmailChangeProcessorV2 processor = new MemberEmailChangeProcessorV2(
            new MemberEmailRuleChain(List.of(new MemberEmailNotBlankRule())), memberService);

    @Test
    void checksRulesThenDelegatesToMemberService() {
        MemberView expected = new MemberView(1L, "Ada", "ada@new.example.com", 5);
        when(memberService.changeEmail(1L, "ada@new.example.com")).thenReturn(expected);

        assertThat(processor.process(new MemberEmailCommand(1L, "ada@new.example.com"))).isSameAs(expected);
    }

    @Test
    void blankEmailNeverReachesTheService() {
        assertThatThrownBy(() -> processor.process(new MemberEmailCommand(1L, " ")))
                .isInstanceOf(ValidationFailedException.class);
        verifyNoInteractions(memberService);
    }
}
