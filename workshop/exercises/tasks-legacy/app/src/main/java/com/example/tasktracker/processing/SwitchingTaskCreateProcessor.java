package com.example.tasktracker.processing;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.TaskCreateCommand;
import com.example.tasktracker.web.dto.TaskView;

@Primary
@Component
public class SwitchingTaskCreateProcessor implements Processor<TaskCreateCommand, TaskView> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingTaskCreateProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public TaskView process(TaskCreateCommand command) {
        String beanName = features.descriptionV2()
                ? Constants.BeanNames.TASK_CREATE_PROCESSOR_V2
                : Constants.BeanNames.TASK_CREATE_PROCESSOR;
        return ((Processor<TaskCreateCommand, TaskView>) context.getBean(beanName, Processor.class)).process(command);
    }
}