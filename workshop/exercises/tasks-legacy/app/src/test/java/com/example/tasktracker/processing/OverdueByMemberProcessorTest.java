package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.event.OverdueByMemberReportedEvent;
import com.example.tasktracker.service.AbstractOverdueByMemberMockitoTest;
import com.example.tasktracker.service.OverdueByMemberQuery;
import com.example.tasktracker.service.OverdueReportService;
import com.example.tasktracker.web.dto.MemberOverdueView;
import com.example.tasktracker.web.dto.OverdueByMemberView;

class OverdueByMemberProcessorTest extends AbstractOverdueByMemberMockitoTest {

    @Mock
    private OverdueReportService service;
    @Mock
    private ApplicationEventPublisher events;
    @InjectMocks
    private OverdueByMemberProcessor processor;

    private final OverdueByMemberQuery query = new OverdueByMemberQuery();

    @Test
    void returnsServiceReportAndPublishesTotals() {
        OverdueByMemberView report = viewOf(3, new MemberOverdueView(1L, "Ada", 2),
                new MemberOverdueView(2L, "Bob", 0));
        when(service.overdueByMember(query)).thenReturn(report);

        assertThat(processor.process(query)).isSameAs(report);

        verify(events).publishEvent(new OverdueByMemberReportedEvent(2, 5, 3));
        verifyNoMoreInteractions(events);
    }

    @Test
    void publishesZeroTotalsForAnEmptyReport() {
        when(service.overdueByMember(query)).thenReturn(viewOf(0));

        processor.process(query);

        verify(events).publishEvent(new OverdueByMemberReportedEvent(0, 0, 0));
    }

    @Test
    void isRegisteredUnderTheOverdueByMemberOperation() {
        assertThat(processor.operation()).isEqualTo(Constants.Operations.OVERDUE_BY_MEMBER_REPORT);
    }
}
