package com.example.tasktracker.processing;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.MemberLookupQuery;
import com.example.tasktracker.web.dto.MemberView;

@Primary
@Component
public class SwitchingMemberLookupProcessor implements Processor<MemberLookupQuery, MemberView> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingMemberLookupProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public MemberView process(MemberLookupQuery query) {
        String beanName = features.memberLookupV2()
                ? Constants.BeanNames.MEMBER_LOOKUP_PROCESSOR_V2
                : Constants.BeanNames.MEMBER_LOOKUP_PROCESSOR;
        return ((Processor<MemberLookupQuery, MemberView>) context.getBean(beanName, Processor.class))
                .process(query);
    }
}
