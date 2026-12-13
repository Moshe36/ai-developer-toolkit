package com.example.tasktracker.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.service.TaskTitleCommand;
import com.example.tasktracker.web.dto.ChangeTitleRequest;

class TaskTitleCommandMapperTest {

    @Test
    void mapsPathIdAndRequestTitleToCommand() {
        TaskTitleCommand command = new TaskTitleCommandMapper().toCommand(7L, new ChangeTitleRequest("Hello"));
        assertThat(command.taskId()).isEqualTo(7L);
        assertThat(command.title()).isEqualTo("Hello");
    }
}
