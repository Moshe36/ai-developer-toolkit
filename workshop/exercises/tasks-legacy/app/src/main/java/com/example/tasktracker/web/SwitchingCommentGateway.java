package com.example.tasktracker.web;

import java.util.List;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.web.dto.AddCommentRequest;
import com.example.tasktracker.web.dto.CommentView;

@Primary
@Component
public class SwitchingCommentGateway implements CommentGateway {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingCommentGateway(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    private CommentGateway target() {
        String beanName = features.commentV2()
                ? Constants.BeanNames.COMMENT_GATEWAY_V2
                : Constants.BeanNames.COMMENT_GATEWAY;
        return context.getBean(beanName, CommentGateway.class);
    }

    @Override
    public CommentView addComment(Long taskId, AddCommentRequest request) {
        return target().addComment(taskId, request);
    }

    @Override
    public List<CommentView> listComments(Long taskId) {
        return target().listComments(taskId);
    }
}
