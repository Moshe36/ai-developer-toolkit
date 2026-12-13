package com.example.tasktracker.processing;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.MemberNameCommand;
import com.example.tasktracker.web.dto.MemberView;

@Primary
@Component
public class SwitchingMemberNameProcessor implements Processor<MemberNameCommand, MemberView> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingMemberNameProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public MemberView process(MemberNameCommand command) {
        String beanName = features.memberNameV2()
                ? Constants.BeanNames.MEMBER_NAME_PROCESSOR_V2
                : Constants.BeanNames.MEMBER_NAME_PROCESSOR;
        return ((Processor<MemberNameCommand, MemberView>) context.getBean(beanName, Processor.class))
                .process(command);
    }
}