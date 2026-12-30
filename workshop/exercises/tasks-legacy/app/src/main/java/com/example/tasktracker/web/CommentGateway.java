package com.example.tasktracker.web;

import java.util.List;

import com.example.tasktracker.web.dto.AddCommentRequest;
import com.example.tasktracker.web.dto.CommentView;

public interface CommentGateway {

    CommentView addComment(Long taskId, AddCommentRequest request);

    List<CommentView> listComments(Long taskId);
}
