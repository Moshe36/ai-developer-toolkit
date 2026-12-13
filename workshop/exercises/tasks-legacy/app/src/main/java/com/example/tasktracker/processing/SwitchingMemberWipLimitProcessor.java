package com.example.tasktracker.processing;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.MemberWipLimitCommand;
import com.example.tasktracker.web.dto.MemberView;

@Primary
@Component
public class SwitchingMemberWipLimitProcessor implements Processor<MemberWipLimitCommand, MemberView> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingMemberWipLimitProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public MemberView process(MemberWipLimitCommand command) {
        String beanName = features.memberWipLimitV2()
                ? Constants.BeanNames.MEMBER_WIP_LIMIT_PROCESSOR_V2
                : Constants.BeanNames.MEMBER_WIP_LIMIT_PROCESSOR;
        return ((Processor<MemberWipLimitCommand, MemberView>) context.getBean(beanName, Processor.class))
                .process(command);
    }
}