package com.example.tasktracker.port.in;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.web.dto.CommentView;

@Component
public class ListCommentsHandler implements CommentHandler<CommentListQuery, List<CommentView>> {

    private final ListCommentsUseCase useCase;

    public ListCommentsHandler(ListCommentsUseCase useCase) {
        this.useCase = useCase;
    }

    @Override
    public Class<CommentListQuery> inputType() {
        return CommentListQuery.class;
    }

    @Override
    public List<CommentView> handle(CommentListQuery input) {
        return useCase.listComments(input);
    }
}
