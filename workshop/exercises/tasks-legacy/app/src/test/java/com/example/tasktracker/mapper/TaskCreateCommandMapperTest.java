package com.example.tasktracker.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.service.TaskCreateCommand;
import com.example.tasktracker.web.dto.CreateTaskRequest;

class TaskCreateCommandMapperTest {

    @Test
    void mapsTitleAndDescription() {
        TaskCreateCommand command = new TaskCreateCommandMapper().toCommand(new CreateTaskRequest("t", "d"));
        assertThat(command).isEqualTo(new TaskCreateCommand("t", "d"));
    }
}