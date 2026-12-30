package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.CompletedTasksQuery;
import com.example.tasktracker.web.dto.CompletedTasksView;

class SwitchingCompletedTasksProcessorTest {

    private final CompletedTasksQuery query = new CompletedTasksQuery(LocalDate.parse("2026-03-01"),
            LocalDate.parse("2026-03-01"), null);
    private final CompletedTasksView view = new CompletedTasksView(query.start(), query.end(), 0, List.of());

    @SuppressWarnings("unchecked")
    private Processor<CompletedTasksQuery, CompletedTasksView> processorReturningView() {
        Processor<CompletedTasksQuery, CompletedTasksView> processor = mock(Processor.class);
        when(processor.process(query)).thenReturn(view);
        return processor;
    }

    @Test
    void flagOffUsesTheOriginalProcessor() {
        ApplicationContext context = mock(ApplicationContext.class);
        Processor<CompletedTasksQuery, CompletedTasksView> original = processorReturningView();
        when(context.getBean(Constants.BeanNames.COMPLETED_TASKS_PROCESSOR, Processor.class)).thenReturn(original);

        FeatureProperties features = new FeatureProperties(false);
        assertThat(new SwitchingCompletedTasksProcessor(features, context).process(query)).isSameAs(view);

        verify(context, never()).getBean(Constants.BeanNames.COMPLETED_TASKS_PROCESSOR_V2, Processor.class);
    }

    @Test
    void flagOnUsesTheSecondProcessor() {
        ApplicationContext context = mock(ApplicationContext.class);
        Processor<CompletedTasksQuery, CompletedTasksView> second = processorReturningView();
        when(context.getBean(Constants.BeanNames.COMPLETED_TASKS_PROCESSOR_V2, Processor.class)).thenReturn(second);

        FeatureProperties features = new FeatureProperties(false, false, false, false, false, false, false, false,
                false, false, true);
        assertThat(new SwitchingCompletedTasksProcessor(features, context).process(query)).isSameAs(view);

        verify(context, never()).getBean(Constants.BeanNames.COMPLETED_TASKS_PROCESSOR, Processor.class);
    }
}
