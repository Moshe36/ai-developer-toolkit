package com.example.tasktracker.port.out;

import com.example.tasktracker.web.dto.TaskView;

public interface TaskDescriptionPort {

    TaskView changeDescription(Long taskId, String description);
}
