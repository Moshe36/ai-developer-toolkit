package com.example.tasktracker.port.in;

import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.web.dto.CommentView;

public interface AddCommentUseCase {

    CommentView addComment(CommentCreateCommand command);
}
