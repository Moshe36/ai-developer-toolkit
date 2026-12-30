package com.example.tasktracker.processing;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.web.dto.TaskView;

@Primary
@Component
public class SwitchingTaskDescriptionProcessor implements Processor<TaskDescriptionCommand, TaskView> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingTaskDescriptionProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public TaskView process(TaskDescriptionCommand command) {
        String beanName = features.descriptionV2()
                ? Constants.BeanNames.TASK_DESCRIPTION_PROCESSOR_V2
                : Constants.BeanNames.TASK_DESCRIPTION_PROCESSOR;
        return ((Processor<TaskDescriptionCommand, TaskView>) context.getBean(beanName, Processor.class))
                .process(command);
    }
}