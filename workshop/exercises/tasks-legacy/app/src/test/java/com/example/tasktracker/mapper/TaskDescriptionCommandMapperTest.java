package com.example.tasktracker.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.web.dto.ChangeDescriptionRequest;

class TaskDescriptionCommandMapperTest {

    @Test
    void mapsIdAndDescription() {
        TaskDescriptionCommand command = new TaskDescriptionCommandMapper()
                .toCommand(4L, new ChangeDescriptionRequest("d"));
        assertThat(command).isEqualTo(new TaskDescriptionCommand(4L, "d"));
    }
}