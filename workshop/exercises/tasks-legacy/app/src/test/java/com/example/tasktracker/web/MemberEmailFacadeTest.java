package com.example.tasktracker.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.mapper.MemberEmailCommandMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.MemberEmailCommand;
import com.example.tasktracker.web.dto.ChangeEmailRequest;
import com.example.tasktracker.web.dto.MemberView;

@ExtendWith(MockitoExtension.class)
class MemberEmailFacadeTest {

    @Mock
    private Processor<MemberEmailCommand, MemberView> processor;

    @Test
    void mapsRequestToCommandAndReturnsProcessorResult() {
        MemberEmailFacade facade = new MemberEmailFacade(processor, new MemberEmailCommandMapper());
        MemberView expected = new MemberView(3L, "Ada", "ada@new.example.com", 5);
        when(processor.process(new MemberEmailCommand(3L, "ada@new.example.com"))).thenReturn(expected);

        assertThat(facade.changeEmail(3L, new ChangeEmailRequest("ada@new.example.com"))).isSameAs(expected);
        verify(processor).process(new MemberEmailCommand(3L, "ada@new.example.com"));
    }
}
