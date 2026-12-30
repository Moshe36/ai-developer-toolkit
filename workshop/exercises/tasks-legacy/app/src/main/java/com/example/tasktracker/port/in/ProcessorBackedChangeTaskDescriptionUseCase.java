package com.example.tasktracker.port.in;

import org.springframework.stereotype.Service;

import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.web.dto.TaskView;

@Service
public class ProcessorBackedChangeTaskDescriptionUseCase implements ChangeTaskDescriptionUseCase {

    private final Processor<TaskDescriptionCommand, TaskView> descriptionProcessor;

    public ProcessorBackedChangeTaskDescriptionUseCase(
            Processor<TaskDescriptionCommand, TaskView> descriptionProcessor) {
        this.descriptionProcessor = descriptionProcessor;
    }

    @Override
    public TaskView changeDescription(TaskDescriptionCommand command) {
        return descriptionProcessor.process(command);
    }
}
