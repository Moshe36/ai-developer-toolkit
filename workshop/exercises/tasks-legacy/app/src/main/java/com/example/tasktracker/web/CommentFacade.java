package com.example.tasktracker.web;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.mapper.CommentCreateCommandMapper;
import com.example.tasktracker.mapper.CommentListQueryMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.service.CommentValidator;
import com.example.tasktracker.web.dto.AddCommentRequest;
import com.example.tasktracker.web.dto.CommentView;

@Component
public class CommentFacade implements CommentGateway {

    private final Processor<CommentCreateCommand, CommentView> createProcessor;
    private final CommentCreateCommandMapper commandMapper;
    private final CommentValidator validator;
    private final Processor<CommentListQuery, List<CommentView>> listProcessor;
    private final CommentListQueryMapper queryMapper;

    public CommentFacade(Processor<CommentCreateCommand, CommentView> createProcessor,
            CommentCreateCommandMapper commandMapper, CommentValidator validator,
            Processor<CommentListQuery, List<CommentView>> listProcessor, CommentListQueryMapper queryMapper) {
        this.createProcessor = createProcessor;
        this.commandMapper = commandMapper;
        this.validator = validator;
        this.listProcessor = listProcessor;
        this.queryMapper = queryMapper;
    }

    @Override
    public CommentView addComment(Long taskId, AddCommentRequest request) {
        validator.validateAuthorId(request.authorId());
        validator.validateText(request.text());
        return createProcessor.process(commandMapper.toCommand(taskId, request));
    }

    @Override
    public List<CommentView> listComments(Long taskId) {
        return listProcessor.process(queryMapper.toQuery(taskId));
    }
}
