package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.TaskDueDateCommand;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@Component(Constants.BeanNames.TASK_DUE_DATE_PROCESSOR)
public class TaskDueDateChangeProcessor implements Processor<TaskDueDateCommand, TaskView> {

    private final TaskService taskService;

    public TaskDueDateChangeProcessor(TaskService taskService) {
        this.taskService = taskService;
    }

    @Override
    public TaskView process(TaskDueDateCommand command) {
        return taskService.changeDueDate(command.taskId(), command.dueDate());
    }
}
