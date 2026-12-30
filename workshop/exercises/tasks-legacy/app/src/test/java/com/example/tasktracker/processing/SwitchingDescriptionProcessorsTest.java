package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.TaskCreateCommand;
import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.web.dto.TaskView;

class SwitchingDescriptionProcessorsTest {

    private final ApplicationContext context = mock(ApplicationContext.class);
    private final TaskView fromLegacy = new TaskView(1L, "legacy", null, null, null);
    private final TaskView fromV2 = new TaskView(2L, "v2", null, null, null);

    @SuppressWarnings("unchecked")
    private <I> Processor<I, TaskView> returning(TaskView view) {
        Processor<I, TaskView> p = mock(Processor.class);
        when(p.process(org.mockito.ArgumentMatchers.any())).thenReturn(view);
        return p;
    }

    @Test
    void createUsesLegacyWhenFlagIsOffAndV2WhenOn() {
        Processor<TaskCreateCommand, TaskView> legacy = returning(fromLegacy);
        Processor<TaskCreateCommand, TaskView> v2 = returning(fromV2);
        when(context.getBean("taskCreateProcessor", Processor.class)).thenReturn(legacy);
        when(context.getBean("taskCreateProcessorV2", Processor.class)).thenReturn(v2);
        TaskCreateCommand command = new TaskCreateCommand("t", "d");

        assertThat(new SwitchingTaskCreateProcessor(new FeatureProperties(false, false), context).process(command))
                .isSameAs(fromLegacy);
        assertThat(new SwitchingTaskCreateProcessor(new FeatureProperties(false, true), context).process(command))
                .isSameAs(fromV2);
    }

    @Test
    void changeUsesLegacyWhenFlagIsOffAndV2WhenOn() {
        Processor<TaskDescriptionCommand, TaskView> legacy = returning(fromLegacy);
        Processor<TaskDescriptionCommand, TaskView> v2 = returning(fromV2);
        when(context.getBean("taskDescriptionProcessor", Processor.class)).thenReturn(legacy);
        when(context.getBean("taskDescriptionProcessorV2", Processor.class)).thenReturn(v2);
        TaskDescriptionCommand command = new TaskDescriptionCommand(1L, "d");

        assertThat(new SwitchingTaskDescriptionProcessor(new FeatureProperties(true, false), context)
                .process(command)).isSameAs(fromLegacy);
        assertThat(new SwitchingTaskDescriptionProcessor(new FeatureProperties(true, true), context)
                .process(command)).isSameAs(fromV2);
    }
}