package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.TaskReopenCommand;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@Component(Constants.BeanNames.TASK_REOPEN_PROCESSOR)
public class TaskReopenProcessor extends AbstractNamedProcessor<TaskReopenCommand, TaskView> {

    private final TaskService taskService;

    public TaskReopenProcessor(TaskService taskService) {
        super(Constants.Operations.TASK_REOPEN);
        this.taskService = taskService;
    }

    @Override
    protected TaskView execute(TaskReopenCommand command) {
        return taskService.reopen(command.taskId());
    }
}
