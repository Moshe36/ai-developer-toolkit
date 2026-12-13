package com.example.tasktracker.processing;

import java.util.List;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.web.dto.CommentView;

@Primary
@Component
public class SwitchingCommentListProcessor implements Processor<CommentListQuery, List<CommentView>> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingCommentListProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CommentView> process(CommentListQuery query) {
        String beanName = features.commentV2()
                ? Constants.BeanNames.COMMENT_LIST_PROCESSOR_V2
                : Constants.BeanNames.COMMENT_LIST_PROCESSOR;
        return ((Processor<CommentListQuery, List<CommentView>>) context.getBean(beanName, Processor.class))
                .process(query);
    }
}
