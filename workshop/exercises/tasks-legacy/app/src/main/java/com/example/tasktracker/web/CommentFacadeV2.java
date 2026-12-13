package com.example.tasktracker.web;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.mapper.CommentRequestMapperV2;
import com.example.tasktracker.port.in.CommentHandlerRegistry;
import com.example.tasktracker.web.dto.AddCommentRequest;
import com.example.tasktracker.web.dto.CommentView;

@Component(Constants.BeanNames.COMMENT_GATEWAY_V2)
public class CommentFacadeV2 implements CommentGateway {

    private final CommentHandlerRegistry handlers;
    private final CommentRequestMapperV2 mapper;

    public CommentFacadeV2(CommentHandlerRegistry handlers, CommentRequestMapperV2 mapper) {
        this.handlers = handlers;
        this.mapper = mapper;
    }

    @Override
    public CommentView addComment(Long taskId, AddCommentRequest request) {
        return handlers.dispatch(mapper.toAddCommand(taskId, request));
    }

    @Override
    public List<CommentView> listComments(Long taskId) {
        return handlers.dispatch(mapper.toListQuery(taskId));
    }
}
