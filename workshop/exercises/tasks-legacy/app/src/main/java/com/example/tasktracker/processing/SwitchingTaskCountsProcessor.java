package com.example.tasktracker.processing;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.TaskCountsQuery;
import com.example.tasktracker.web.dto.TaskCountsView;

@Primary
@Component
public class SwitchingTaskCountsProcessor implements Processor<TaskCountsQuery, TaskCountsView> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingTaskCountsProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public TaskCountsView process(TaskCountsQuery query) {
        String beanName = features.taskCountsV2()
                ? Constants.BeanNames.TASK_COUNTS_PROCESSOR_V2
                : Constants.BeanNames.TASK_COUNTS_PROCESSOR;
        return ((Processor<TaskCountsQuery, TaskCountsView>) context.getBean(beanName, Processor.class))
                .process(query);
    }
}
