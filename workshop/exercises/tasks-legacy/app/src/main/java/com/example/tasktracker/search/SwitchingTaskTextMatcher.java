package com.example.tasktracker.search;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.domain.Task;

@Primary
@Component
public class SwitchingTaskTextMatcher implements TaskTextMatcher {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingTaskTextMatcher(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    public boolean matches(Task task, String searchText) {
        String beanName = features.searchTextV2()
                ? Constants.BeanNames.TASK_TEXT_MATCHER_V2
                : Constants.BeanNames.TASK_TEXT_MATCHER;
        return context.getBean(beanName, TaskTextMatcher.class).matches(task, searchText);
    }
}
