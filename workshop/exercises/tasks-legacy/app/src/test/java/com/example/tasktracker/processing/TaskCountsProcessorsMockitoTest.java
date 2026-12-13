package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.event.TaskCountsReportedEvent;
import com.example.tasktracker.service.TaskCountsQuery;
import com.example.tasktracker.service.TaskReportService;
import com.example.tasktracker.web.dto.TaskCountsView;

class TaskCountsProcessorsMockitoTest extends AbstractTaskCountsProcessorMockitoTest {

    @Mock
    private TaskReportService reportService;
    @Mock
    private ApplicationEventPublisher events;

    @Test
    void originalProcessorPublishesTotalOfAllStatuses() {
        TaskCountsQuery query = new TaskCountsQuery(null);
        TaskCountsView view = viewOf(4, 2, 1, 3, 0);
        when(reportService.taskCounts(query)).thenReturn(view);

        TaskCountsView result = new TaskCountsProcessor(reportService, events).process(query);

        assertThat(result).isSameAs(view);
        verify(events).publishEvent(new TaskCountsReportedEvent(query, 7L));
    }

    @Test
    void v2ProcessorPublishesTotalOfAllStatuses() {
        TaskCountsQuery query = new TaskCountsQuery(5L);
        TaskCountsView view = viewOf(0, 0, 0, 0, 0);
        when(reportService.taskCounts(query)).thenReturn(view);

        TaskCountsView result = new TaskCountsProcessorV2(events, reportService).process(query);

        assertThat(result).isSameAs(view);
        verify(events).publishEvent(new TaskCountsReportedEvent(query, 0L));
    }

    @Test
    void v2ProcessorRejectsMissingQueryBeforeTouchingTheService() {
        assertThatThrownBy(() -> new TaskCountsProcessorV2(events, reportService).process(null))
                .isInstanceOf(NullPointerException.class);

        verifyNoInteractions(reportService, events);
    }

    @Test
    void serviceFailureMeansNoEventIsPublished() {
        TaskCountsQuery query = new TaskCountsQuery(999L);
        IllegalStateException failure = new IllegalStateException("unknown member");
        when(reportService.taskCounts(query)).thenThrow(failure);

        assertThatThrownBy(() -> new TaskCountsProcessor(reportService, events).process(query)).isSameAs(failure);

        verifyNoInteractions(events);
    }
}
