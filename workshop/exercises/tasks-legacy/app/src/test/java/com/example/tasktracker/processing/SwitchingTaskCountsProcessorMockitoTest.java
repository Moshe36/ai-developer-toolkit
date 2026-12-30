package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.TaskCountsQuery;
import com.example.tasktracker.web.dto.TaskCountsView;

class SwitchingTaskCountsProcessorMockitoTest extends AbstractTaskCountsProcessorMockitoTest {

    @Mock
    private Processor<TaskCountsQuery, TaskCountsView> original;
    @Mock
    private Processor<TaskCountsQuery, TaskCountsView> second;
    @Mock
    private ApplicationContext context;

    @Test
    void flagOffLooksUpOriginalBeanByConstantName() {
        TaskCountsQuery query = new TaskCountsQuery(1L);
        TaskCountsView view = viewOf(1, 0, 0, 0, 0);
        when(context.getBean(Constants.BeanNames.TASK_COUNTS_PROCESSOR, Processor.class)).thenReturn(original);
        when(original.process(query)).thenReturn(view);

        assertThat(new SwitchingTaskCountsProcessor(new FeatureProperties(false), context).process(query))
                .isSameAs(view);

        verifyNoInteractions(second);
    }

    @Test
    void flagOnLooksUpV2BeanByConstantName() {
        TaskCountsQuery query = new TaskCountsQuery(null);
        TaskCountsView view = viewOf(0, 1, 0, 1, 0);
        when(context.getBean(Constants.BeanNames.TASK_COUNTS_PROCESSOR_V2, Processor.class)).thenReturn(second);
        when(second.process(query)).thenReturn(view);

        assertThat(new SwitchingTaskCountsProcessor(new FeatureProperties(false, false, false, true), context)
                .process(query)).isSameAs(view);

        verifyNoInteractions(original);
    }
}
