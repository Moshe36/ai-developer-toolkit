package com.example.tasktracker.port;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.tasktracker.adapter.out.TaskServiceDescriptionAdapter;
import com.example.tasktracker.port.in.ChangeTaskDescriptionUseCase;
import com.example.tasktracker.port.in.ProcessorBackedChangeTaskDescriptionUseCase;
import com.example.tasktracker.port.out.TaskDescriptionPort;

@SpringBootTest
class TaskDescriptionPortsWiringTest {

    @Autowired
    private ChangeTaskDescriptionUseCase useCase;

    @Autowired
    private TaskDescriptionPort port;

    @Test
    void portsResolveToTheirAdapters() {
        assertThat(useCase).isInstanceOf(ProcessorBackedChangeTaskDescriptionUseCase.class);
        assertThat(port).isInstanceOf(TaskServiceDescriptionAdapter.class);
    }
}
