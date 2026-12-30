package com.example.tasktracker.processing;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.TaskFilter;
import com.example.tasktracker.service.TaskFilterValidator;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@Component(Constants.BeanNames.TASK_SEARCH_PROCESSOR)
public class TaskSearchProcessor implements Processor<TaskFilter, List<TaskView>> {

    private final TaskService taskService;

    public TaskSearchProcessor(TaskService taskService) {
        this.taskService = taskService;
    }

    @Override
    public List<TaskView> process(TaskFilter filter) {
        return taskService.search(TaskFilterValidator.validate(filter));
    }
}
