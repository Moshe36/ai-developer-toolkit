package com.example.tasktracker.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.mapper.MemberLookupQueryMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.MemberLookupQuery;
import com.example.tasktracker.web.dto.MemberView;

@ExtendWith(MockitoExtension.class)
class MemberLookupFacadeTest {

    @Mock
    private Processor<MemberLookupQuery, MemberView> processor;

    @Test
    void mapsIdToQueryAndReturnsProcessorResult() {
        MemberLookupFacade facade = new MemberLookupFacade(processor, new MemberLookupQueryMapper());
        MemberView expected = new MemberView(3L, "Ada", "ada@example.com", 5);
        when(processor.process(new MemberLookupQuery(3L))).thenReturn(expected);

        assertThat(facade.getMember(3L)).isSameAs(expected);
        verify(processor).process(new MemberLookupQuery(3L));
    }
}
