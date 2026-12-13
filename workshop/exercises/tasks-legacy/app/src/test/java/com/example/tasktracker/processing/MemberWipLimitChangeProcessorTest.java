package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.service.MemberWipLimitCommand;
import com.example.tasktracker.web.dto.MemberView;

class MemberWipLimitChangeProcessorTest {

    private final MemberService memberService = mock(MemberService.class);

    @Test
    void delegatesToMemberService() {
        MemberView expected = new MemberView(1L, "Ada", "ada@example.com", 3);
        when(memberService.changeWipLimit(1L, 3)).thenReturn(expected);

        assertThat(new MemberWipLimitChangeProcessor(memberService).process(new MemberWipLimitCommand(1L, 3)))
                .isSameAs(expected);
    }
}