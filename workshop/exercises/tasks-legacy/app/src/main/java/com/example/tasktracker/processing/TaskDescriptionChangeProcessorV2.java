package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.port.out.TaskDescriptionPort;
import com.example.tasktracker.rules.TaskDescriptionRuleChain;
import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.web.dto.TaskView;

@Component(Constants.BeanNames.TASK_DESCRIPTION_PROCESSOR_V2)
public class TaskDescriptionChangeProcessorV2 implements Processor<TaskDescriptionCommand, TaskView> {

    private final TaskDescriptionRuleChain descriptionRules;
    private final TaskDescriptionPort descriptionPort;

    public TaskDescriptionChangeProcessorV2(TaskDescriptionRuleChain descriptionRules,
            TaskDescriptionPort descriptionPort) {
        this.descriptionRules = descriptionRules;
        this.descriptionPort = descriptionPort;
    }

    @Override
    public TaskView process(TaskDescriptionCommand command) {
        String description = descriptionRules.check(command.description());
        return descriptionPort.changeDescription(command.taskId(), description);
    }
}
