package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.event.MemberFetchedEvent;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.rules.MemberIdRequiredRule;
import com.example.tasktracker.rules.MemberLookupRuleChain;
import com.example.tasktracker.service.MemberLookupQuery;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.web.dto.MemberView;

class MemberLookupProcessorV2Test {

    private final MemberService memberService = mock(MemberService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final MemberLookupProcessorV2 processor = new MemberLookupProcessorV2(events,
            new MemberLookupRuleChain(List.of(new MemberIdRequiredRule())), memberService);

    @Test
    void checksRulesThenFetchesAndPublishes() {
        MemberView expected = new MemberView(1L, "Ada", "ada@example.com", 5);
        when(memberService.get(1L)).thenReturn(expected);

        assertThat(processor.process(new MemberLookupQuery(1L))).isSameAs(expected);
        verify(events).publishEvent(new MemberFetchedEvent(1L));
    }

    @Test
    void ruleFailureStopsBeforeService() {
        assertThatThrownBy(() -> processor.process(new MemberLookupQuery(null)))
                .isInstanceOf(InvalidParameterException.class);
        verifyNoInteractions(memberService);
        verifyNoInteractions(events);
    }
}
