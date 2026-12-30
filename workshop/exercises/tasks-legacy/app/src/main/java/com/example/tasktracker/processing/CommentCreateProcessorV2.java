package com.example.tasktracker.processing;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.port.in.AddCommentUseCase;
import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.web.dto.CommentView;

@Component(Constants.BeanNames.COMMENT_CREATE_PROCESSOR_V2)
public class CommentCreateProcessorV2 implements Processor<CommentCreateCommand, CommentView> {

    private final AddCommentUseCase addComment;

    public CommentCreateProcessorV2(AddCommentUseCase addComment) {
        this.addComment = addComment;
    }

    @Override
    public CommentView process(CommentCreateCommand command) {
        return addComment.addComment(command);
    }
}
