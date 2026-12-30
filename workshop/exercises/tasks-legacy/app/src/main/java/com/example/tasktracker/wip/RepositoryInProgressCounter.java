package com.example.tasktracker.wip;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.repository.TaskRepository;

@Component
public class RepositoryInProgressCounter implements InProgressCounter {

    private final TaskRepository taskRepository;

    public RepositoryInProgressCounter(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public long countInProgress(Long memberId) {
        return taskRepository.countByAssigneeIdAndStatus(memberId, TaskStatus.IN_PROGRESS);
    }
}