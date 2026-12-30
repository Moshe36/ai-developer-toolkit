package com.example.tasktracker.service;

import java.util.List;

import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.web.dto.TaskView;

public interface TaskService {

    TaskView create(String title);

    TaskView create(String title, String description);

    TaskView create(String title, String description, java.time.Instant dueDate);

    TaskView create(String title, String description, java.time.Instant dueDate, TaskPriority priority);

    List<TaskView> list();

    List<TaskView> list(TaskStatus status);

    List<TaskView> search(TaskFilter filter);

    TaskView get(Long id);

    TaskView changeTitle(Long id, String title);

    TaskView changeDescription(Long id, String description);

    TaskView changeDueDate(Long id, java.time.Instant dueDate);

    TaskView removeDueDate(Long id);

    TaskView changePriority(Long id, TaskPriority priority);

    TaskView changeStatus(Long id, TaskStatus target);

    TaskView reopen(Long id);

    TaskView assign(Long id, Long memberId);

    TaskView unassign(Long id);
}
