package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.event.MemberFetchedEvent;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.service.MemberLookupQuery;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

class MemberLookupProcessorTest {

    private final MemberService memberService = mock(MemberService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final MemberLookupProcessor processor = new MemberLookupProcessor(memberService, events);

    @Test
    void returnsMemberAndPublishesFetchedEvent() {
        MemberView expected = new MemberView(1L, "Ada", "ada@example.com", 5);
        when(memberService.get(1L)).thenReturn(expected);

        assertThat(processor.process(new MemberLookupQuery(1L))).isSameAs(expected);
        verify(events).publishEvent(new MemberFetchedEvent(1L));
    }

    @Test
    void missingMemberPublishesNothing() {
        when(memberService.get(2L)).thenThrow(new NotFoundException("Member", 2L, null));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> processor.process(new MemberLookupQuery(2L)))
                .isInstanceOf(NotFoundException.class);
        verify(events, never()).publishEvent(any(Object.class));
    }
}
