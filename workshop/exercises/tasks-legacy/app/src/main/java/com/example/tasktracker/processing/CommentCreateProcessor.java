package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.service.CommentService;
import com.example.tasktracker.web.dto.CommentView;

@Component(Constants.BeanNames.COMMENT_CREATE_PROCESSOR)
public class CommentCreateProcessor implements Processor<CommentCreateCommand, CommentView> {

    private final CommentService commentService;

    public CommentCreateProcessor(CommentService commentService) {
        this.commentService = commentService;
    }

    @Override
    public CommentView process(CommentCreateCommand command) {
        return commentService.add(command);
    }
}
