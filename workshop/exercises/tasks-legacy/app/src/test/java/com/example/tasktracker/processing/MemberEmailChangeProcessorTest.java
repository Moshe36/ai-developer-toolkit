package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.service.MemberEmailCommand;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

@ExtendWith(MockitoExtension.class)
class MemberEmailChangeProcessorTest {

    @Mock
    private MemberService memberService;

    @InjectMocks
    private MemberEmailChangeProcessor processor;

    @Test
    void delegatesCommandToMemberService() {
        MemberView expected = new MemberView(1L, "Ada", "new@example.com", 5);
        when(memberService.changeEmail(1L, "new@example.com")).thenReturn(expected);

        assertThat(processor.process(new MemberEmailCommand(1L, "new@example.com"))).isSameAs(expected);
        verify(memberService).changeEmail(1L, "new@example.com");
    }
}
