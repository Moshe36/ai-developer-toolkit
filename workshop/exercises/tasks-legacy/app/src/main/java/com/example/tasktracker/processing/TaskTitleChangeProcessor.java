package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.service.TaskTitleCommand;
import com.example.tasktracker.web.dto.TaskView;

@Component(Constants.BeanNames.TASK_TITLE_PROCESSOR)
public class TaskTitleChangeProcessor implements Processor<TaskTitleCommand, TaskView> {

    private final TaskService taskService;

    public TaskTitleChangeProcessor(TaskService taskService) {
        this.taskService = taskService;
    }

    @Override
    public TaskView process(TaskTitleCommand command) {
        return taskService.changeTitle(command.taskId(), command.title());
    }
}
