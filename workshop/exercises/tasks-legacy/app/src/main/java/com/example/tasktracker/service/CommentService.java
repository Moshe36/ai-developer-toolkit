package com.example.tasktracker.service;

import java.util.List;

import com.example.tasktracker.web.dto.CommentView;

public interface CommentService {

    CommentView add(CommentCreateCommand command);

    List<CommentView> list(CommentListQuery query);
}
