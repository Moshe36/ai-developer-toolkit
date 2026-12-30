package com.example.tasktracker.port.in;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.web.dto.CommentView;

@Component
public class AddCommentHandler implements CommentHandler<CommentCreateCommand, CommentView> {

    private final AddCommentUseCase useCase;

    public AddCommentHandler(AddCommentUseCase useCase) {
        this.useCase = useCase;
    }

    @Override
    public Class<CommentCreateCommand> inputType() {
        return CommentCreateCommand.class;
    }

    @Override
    public CommentView handle(CommentCreateCommand input) {
        return useCase.addComment(input);
    }
}
