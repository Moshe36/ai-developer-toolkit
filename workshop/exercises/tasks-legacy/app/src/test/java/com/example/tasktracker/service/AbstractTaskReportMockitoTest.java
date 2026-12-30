package com.example.tasktracker.service;

import java.time.Instant;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;

@ExtendWith(MockitoExtension.class)
abstract class AbstractTaskReportMockitoTest {

    protected Task newTask(TaskStatus status, Member assignee, Instant due) {
        Task task = new Task();
        task.setStatus(status);
        task.setAssignee(assignee);
        task.setDueDate(due);
        return task;
    }

    protected Task newTask(TaskStatus status) {
        return newTask(status, null, null);
    }
}
