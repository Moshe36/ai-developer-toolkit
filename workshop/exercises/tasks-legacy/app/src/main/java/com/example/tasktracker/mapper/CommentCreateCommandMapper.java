package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.web.dto.AddCommentRequest;

@Component
public class CommentCreateCommandMapper {

    public CommentCreateCommand toCommand(Long taskId, AddCommentRequest request) {
        return new CommentCreateCommand(taskId, request.authorId(), request.text());
    }
}
