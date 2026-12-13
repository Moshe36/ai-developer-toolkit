package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.event.MemberWorkloadReportedEvent;
import com.example.tasktracker.service.MemberWorkloadQuery;
import com.example.tasktracker.service.MemberWorkloadService;
import com.example.tasktracker.web.dto.MemberWorkloadView;

class MemberWorkloadProcessorTest {

    private final MemberWorkloadService service = mock(MemberWorkloadService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final MemberWorkloadQuery query = new MemberWorkloadQuery();
    private final List<MemberWorkloadView> report = List.of(new MemberWorkloadView(2L, "Bob", 2, 1),
            new MemberWorkloadView(1L, "Ada", 1, 0));

    MemberWorkloadProcessorTest() {
        when(service.memberWorkload(query)).thenReturn(report);
    }

    @Test
    void originalProcessorReturnsReportAndPublishesEvent() {
        assertThat(new MemberWorkloadProcessor(service, events).process(query)).isSameAs(report);
        assertPublished();
    }

    @Test
    void v2ProcessorReturnsReportAndPublishesEvent() {
        assertThat(new MemberWorkloadProcessorV2(events, service).process(query)).isSameAs(report);
        assertPublished();
    }

    private void assertPublished() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue()).isEqualTo(new MemberWorkloadReportedEvent(2, 3L));
    }
}