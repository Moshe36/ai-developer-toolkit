package com.example.tasktracker.processing;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.CompletedTasksQuery;
import com.example.tasktracker.web.dto.CompletedTasksView;

@Primary
@Component
public class SwitchingCompletedTasksProcessor implements Processor<CompletedTasksQuery, CompletedTasksView> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingCompletedTasksProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public CompletedTasksView process(CompletedTasksQuery query) {
        String beanName = features.completedTasksV2()
                ? Constants.BeanNames.COMPLETED_TASKS_PROCESSOR_V2
                : Constants.BeanNames.COMPLETED_TASKS_PROCESSOR;
        return ((Processor<CompletedTasksQuery, CompletedTasksView>) context.getBean(beanName, Processor.class))
                .process(query);
    }
}
