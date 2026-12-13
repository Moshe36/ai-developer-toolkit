package com.example.tasktracker.processing;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.port.in.ListCommentsUseCase;
import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.web.dto.CommentView;

@Component(Constants.BeanNames.COMMENT_LIST_PROCESSOR_V2)
public class CommentListProcessorV2 implements Processor<CommentListQuery, List<CommentView>> {

    private final ListCommentsUseCase listComments;

    public CommentListProcessorV2(ListCommentsUseCase listComments) {
        this.listComments = listComments;
    }

    @Override
    public List<CommentView> process(CommentListQuery query) {
        return listComments.listComments(query);
    }
}
