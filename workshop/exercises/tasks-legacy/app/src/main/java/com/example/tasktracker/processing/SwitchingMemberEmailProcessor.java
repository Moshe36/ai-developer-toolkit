package com.example.tasktracker.processing;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.MemberEmailCommand;
import com.example.tasktracker.web.dto.MemberView;

@Primary
@Component
public class SwitchingMemberEmailProcessor implements Processor<MemberEmailCommand, MemberView> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingMemberEmailProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public MemberView process(MemberEmailCommand command) {
        String beanName = features.memberEmailV2()
                ? Constants.BeanNames.MEMBER_EMAIL_PROCESSOR_V2
                : Constants.BeanNames.MEMBER_EMAIL_PROCESSOR;
        return ((Processor<MemberEmailCommand, MemberView>) context.getBean(beanName, Processor.class))
                .process(command);
    }
}
