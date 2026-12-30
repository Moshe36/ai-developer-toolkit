package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.rules.MemberWipLimitRangeRule;
import com.example.tasktracker.rules.MemberWipLimitRuleChain;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.service.MemberWipLimitCommand;
import com.example.tasktracker.web.dto.MemberView;

class MemberWipLimitChangeProcessorV2Test {

    private final MemberService memberService = mock(MemberService.class);
    private final MemberWipLimitChangeProcessorV2 processor = new MemberWipLimitChangeProcessorV2(
            new MemberWipLimitRuleChain(List.of(new MemberWipLimitRangeRule())), memberService);

    @Test
    void checksRulesThenDelegatesToMemberService() {
        MemberView expected = new MemberView(1L, "Ada", "ada@example.com", 20);
        when(memberService.changeWipLimit(1L, 20)).thenReturn(expected);

        assertThat(processor.process(new MemberWipLimitCommand(1L, 20))).isSameAs(expected);
    }

    @Test
    void outOfRangeLimitNeverReachesTheService() {
        assertThatThrownBy(() -> processor.process(new MemberWipLimitCommand(1L, 21)))
                .isInstanceOfSatisfying(ValidationFailedException.class,
                        e -> assertThat(e.getField()).isEqualTo("wipLimit"));
        assertThatThrownBy(() -> processor.process(new MemberWipLimitCommand(1L, 0)))
                .isInstanceOf(ValidationFailedException.class);
        verifyNoInteractions(memberService);
    }
}