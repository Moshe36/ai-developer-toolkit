package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.service.MemberNameCommand;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

@ExtendWith(MockitoExtension.class)
class MemberNameChangeProcessorTest {

    @Mock
    private MemberService memberService;

    @InjectMocks
    private MemberNameChangeProcessor processor;

    @Test
    void delegatesCommandToMemberService() {
        MemberView expected = new MemberView(1L, "Ada King", "ada@example.com", 5);
        when(memberService.changeName(1L, "Ada King")).thenReturn(expected);

        assertThat(processor.process(new MemberNameCommand(1L, "Ada King"))).isSameAs(expected);
        verify(memberService).changeName(1L, "Ada King");
    }
}
