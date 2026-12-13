package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.rules.MemberNameNotBlankRule;
import com.example.tasktracker.rules.MemberNameRuleChain;
import com.example.tasktracker.service.MemberNameCommand;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

class MemberNameChangeProcessorV2Test {

    private final MemberService memberService = mock(MemberService.class);
    private final MemberNameChangeProcessorV2 processor = new MemberNameChangeProcessorV2(
            new MemberNameRuleChain(List.of(new MemberNameNotBlankRule())), memberService);

    @Test
    void checksRulesThenDelegatesToMemberService() {
        MemberView expected = new MemberView(1L, "Ada King", "ada@example.com", 5);
        when(memberService.changeName(1L, "Ada King")).thenReturn(expected);

        assertThat(processor.process(new MemberNameCommand(1L, "Ada King"))).isSameAs(expected);
    }

    @Test
    void blankNameNeverReachesTheService() {
        assertThatThrownBy(() -> processor.process(new MemberNameCommand(1L, " ")))
                .isInstanceOf(ValidationFailedException.class);
        verifyNoInteractions(memberService);
    }
}