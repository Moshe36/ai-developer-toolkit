package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.CommentListQuery;

@Component
public class CommentListQueryMapper {

    public CommentListQuery toQuery(Long taskId) {
        return new CommentListQuery(taskId);
    }
}
