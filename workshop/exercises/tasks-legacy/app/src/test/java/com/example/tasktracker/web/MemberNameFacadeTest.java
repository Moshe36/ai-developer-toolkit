package com.example.tasktracker.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.mapper.MemberNameCommandMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.MemberNameCommand;
import com.example.tasktracker.web.dto.ChangeNameRequest;
import com.example.tasktracker.web.dto.MemberView;

@ExtendWith(MockitoExtension.class)
class MemberNameFacadeTest {

    @Mock
    private Processor<MemberNameCommand, MemberView> processor;

    @Test
    void mapsRequestToCommandAndReturnsProcessorResult() {
        MemberNameFacade facade = new MemberNameFacade(processor, new MemberNameCommandMapper());
        MemberView expected = new MemberView(3L, "Ada King", "ada@example.com", 5);
        when(processor.process(new MemberNameCommand(3L, "Ada King"))).thenReturn(expected);

        assertThat(facade.changeName(3L, new ChangeNameRequest("Ada King"))).isSameAs(expected);
        verify(processor).process(new MemberNameCommand(3L, "Ada King"));
    }
}