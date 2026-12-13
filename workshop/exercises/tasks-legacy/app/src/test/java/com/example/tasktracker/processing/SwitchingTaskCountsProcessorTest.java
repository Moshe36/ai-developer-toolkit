package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.service.TaskCountsQuery;
import com.example.tasktracker.web.dto.TaskCountsView;

class SwitchingTaskCountsProcessorTest {

    @SuppressWarnings("unchecked")
    private final Processor<TaskCountsQuery, TaskCountsView> legacy = mock(Processor.class);
    @SuppressWarnings("unchecked")
    private final Processor<TaskCountsQuery, TaskCountsView> v2 = mock(Processor.class);
    private final ApplicationContext context = mock(ApplicationContext.class);

    private final TaskCountsQuery query = new TaskCountsQuery(null);
    private final TaskCountsView expected = new TaskCountsView(Map.of(TaskStatus.TODO, 0L), 0, 0);

    @Test
    void usesOriginalProcessorWhenFlagIsOff() {
        when(context.getBean("taskCountsProcessor", Processor.class)).thenReturn(legacy);
        when(legacy.process(query)).thenReturn(expected);

        assertThat(new SwitchingTaskCountsProcessor(new FeatureProperties(false), context).process(query))
                .isSameAs(expected);
        verifyNoInteractions(v2);
    }

    @Test
    void usesV2ProcessorWhenFlagIsOn() {
        when(context.getBean("taskCountsProcessorV2", Processor.class)).thenReturn(v2);
        when(v2.process(query)).thenReturn(expected);

        assertThat(new SwitchingTaskCountsProcessor(new FeatureProperties(false, false, false, true), context)
                .process(query)).isSameAs(expected);
        verifyNoInteractions(legacy);
    }
}
