package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.port.out.TaskDescriptionPort;
import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.web.dto.TaskView;

@Component(Constants.BeanNames.TASK_DESCRIPTION_PROCESSOR)
public class TaskDescriptionChangeProcessor implements Processor<TaskDescriptionCommand, TaskView> {

    private final TaskDescriptionPort descriptionPort;

    public TaskDescriptionChangeProcessor(TaskDescriptionPort descriptionPort) {
        this.descriptionPort = descriptionPort;
    }

    @Override
    public TaskView process(TaskDescriptionCommand command) {
        return descriptionPort.changeDescription(command.taskId(), command.description());
    }
}
