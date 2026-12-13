package com.example.tasktracker.processing;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.service.CommentService;
import com.example.tasktracker.web.dto.CommentView;

@Component(Constants.BeanNames.COMMENT_LIST_PROCESSOR)
public class CommentListProcessor implements Processor<CommentListQuery, List<CommentView>> {

    private final CommentService commentService;

    public CommentListProcessor(CommentService commentService) {
        this.commentService = commentService;
    }

    @Override
    public List<CommentView> process(CommentListQuery query) {
        return commentService.list(query);
    }
}
