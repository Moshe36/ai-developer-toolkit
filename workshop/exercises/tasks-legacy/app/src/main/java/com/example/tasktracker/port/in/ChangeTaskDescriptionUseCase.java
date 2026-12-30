package com.example.tasktracker.port.in;

import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.web.dto.TaskView;

public interface ChangeTaskDescriptionUseCase {

    TaskView changeDescription(TaskDescriptionCommand command);
}
