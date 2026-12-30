package com.example.tasktracker.processing;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.web.dto.CommentView;

@Primary
@Component
public class SwitchingCommentCreateProcessor implements Processor<CommentCreateCommand, CommentView> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingCommentCreateProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public CommentView process(CommentCreateCommand command) {
        String beanName = features.commentV2()
                ? Constants.BeanNames.COMMENT_CREATE_PROCESSOR_V2
                : Constants.BeanNames.COMMENT_CREATE_PROCESSOR;
        return ((Processor<CommentCreateCommand, CommentView>) context.getBean(beanName, Processor.class))
                .process(command);
    }
}
