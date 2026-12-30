package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.EnumMap;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.event.TaskCountsReportedEvent;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.service.TaskCountsQuery;
import com.example.tasktracker.service.TaskReportService;
import com.example.tasktracker.web.dto.TaskCountsView;

class TaskCountsProcessorTest {

    private final TaskReportService service = mock(TaskReportService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final TaskCountsQuery query = new TaskCountsQuery(7L);
    private final TaskCountsView view;

    TaskCountsProcessorTest() {
        EnumMap<TaskStatus, Long> counts = new EnumMap<>(TaskStatus.class);
        counts.put(TaskStatus.TODO, 2L);
        counts.put(TaskStatus.IN_PROGRESS, 1L);
        counts.put(TaskStatus.DONE, 0L);
        view = new TaskCountsView(counts, 0, 1);
        when(service.taskCounts(query)).thenReturn(view);
    }

    @Test
    void originalProcessorReturnsReportAndPublishesEvent() {
        assertThat(new TaskCountsProcessor(service, events).process(query)).isSameAs(view);
        assertPublished();
    }

    @Test
    void v2ProcessorReturnsReportAndPublishesEvent() {
        assertThat(new TaskCountsProcessorV2(events, service).process(query)).isSameAs(view);
        assertPublished();
    }

    private void assertPublished() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue()).isEqualTo(new TaskCountsReportedEvent(query, 3L));
    }
}
