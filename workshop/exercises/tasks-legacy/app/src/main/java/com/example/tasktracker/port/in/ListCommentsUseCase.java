package com.example.tasktracker.port.in;

import java.util.List;

import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.web.dto.CommentView;

public interface ListCommentsUseCase {

    List<CommentView> listComments(CommentListQuery query);
}
