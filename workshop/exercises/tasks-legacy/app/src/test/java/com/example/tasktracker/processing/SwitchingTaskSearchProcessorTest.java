package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.TaskFilter;
import com.example.tasktracker.web.dto.TaskView;

class SwitchingTaskSearchProcessorTest {

    @SuppressWarnings("unchecked")
    private final Processor<TaskFilter, List<TaskView>> legacy = mock(Processor.class);
    @SuppressWarnings("unchecked")
    private final Processor<TaskFilter, List<TaskView>> v2 = mock(Processor.class);
    private final ApplicationContext context = mock(ApplicationContext.class);

    private final TaskFilter filter = TaskFilter.builder().unassigned(true).build();

    @Test
    void usesLegacyProcessorWhenFlagIsOff() {
        when(context.getBean("taskSearchProcessor", Processor.class)).thenReturn(legacy);
        List<TaskView> expected = List.of();
        when(legacy.process(filter)).thenReturn(expected);

        assertThat(new SwitchingTaskSearchProcessor(new FeatureProperties(false), context).process(filter))
                .isSameAs(expected);
        verifyNoInteractions(v2);
    }

    @Test
    void usesV2ProcessorWhenFlagIsOn() {
        when(context.getBean("taskSearchProcessorV2", Processor.class)).thenReturn(v2);
        List<TaskView> expected = List.of();
        when(v2.process(filter)).thenReturn(expected);

        assertThat(new SwitchingTaskSearchProcessor(new FeatureProperties(true), context).process(filter))
                .isSameAs(expected);
        verifyNoInteractions(legacy);
    }
}
