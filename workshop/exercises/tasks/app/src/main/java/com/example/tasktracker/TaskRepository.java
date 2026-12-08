package com.example.tasktracker;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByStatus(TaskStatus status);

    List<Task> findByAssigneeIsNull();

    List<Task> findByAssigneeIsNullAndStatus(TaskStatus status);

    List<Task> findByAssigneeId(Long assigneeId);

    List<Task> findByAssigneeIdAndStatus(Long assigneeId, TaskStatus status);

    long countByAssigneeIdAndStatus(Long assigneeId, TaskStatus status);
}
