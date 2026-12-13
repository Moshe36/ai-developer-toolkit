package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.TaskPriorityCommand;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@Component(Constants.BeanNames.TASK_PRIORITY_PROCESSOR)
public class TaskPriorityChangeProcessor implements Processor<TaskPriorityCommand, TaskView> {

    private final TaskService taskService;

    public TaskPriorityChangeProcessor(TaskService taskService) {
        this.taskService = taskService;
    }

    @Override
    public TaskView process(TaskPriorityCommand command) {
        return taskService.changePriority(command.taskId(), command.priority());
    }
}