package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.web.dto.AddCommentRequest;

@Component
public class CommentRequestMapperV2 {

    public CommentCreateCommand toAddCommand(Long taskId, AddCommentRequest request) {
        return new CommentCreateCommand(taskId, request.authorId(), request.text());
    }

    public CommentListQuery toListQuery(Long taskId) {
        return new CommentListQuery(taskId);
    }
}
