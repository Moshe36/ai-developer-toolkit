package com.example.tasktracker.adapter.out;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.port.out.CommentTaskPort;
import com.example.tasktracker.repository.TaskRepository;

@Component
public class TaskRepositoryCommentTaskAdapter implements CommentTaskPort {

    private final TaskRepository taskRepository;

    public TaskRepositoryCommentTaskAdapter(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    @Override
    public void requireTask(Long taskId) {
        if (!taskRepository.existsById(taskId)) {
            throw new NotFoundException(Constants.EntityNames.TASK, taskId, null);
        }
    }
}
