package com.example.tasktracker.processing;

import java.util.List;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.TaskFilter;
import com.example.tasktracker.web.dto.TaskView;

@Primary
@Component
public class SwitchingTaskSearchProcessor implements Processor<TaskFilter, List<TaskView>> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingTaskSearchProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<TaskView> process(TaskFilter filter) {
        String beanName = features.searchV2()
                ? Constants.BeanNames.TASK_SEARCH_PROCESSOR_V2
                : Constants.BeanNames.TASK_SEARCH_PROCESSOR;
        return ((Processor<TaskFilter, List<TaskView>>) context.getBean(beanName, Processor.class)).process(filter);
    }
}
