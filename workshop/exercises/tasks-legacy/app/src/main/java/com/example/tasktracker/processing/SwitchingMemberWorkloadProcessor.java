package com.example.tasktracker.processing;

import java.util.List;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.MemberWorkloadQuery;
import com.example.tasktracker.web.dto.MemberWorkloadView;

@Primary
@Component
public class SwitchingMemberWorkloadProcessor implements Processor<MemberWorkloadQuery, List<MemberWorkloadView>> {

    private final FeatureProperties features;
    private final ApplicationContext context;

    public SwitchingMemberWorkloadProcessor(FeatureProperties features, ApplicationContext context) {
        this.features = features;
        this.context = context;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<MemberWorkloadView> process(MemberWorkloadQuery query) {
        String beanName = features.memberWorkloadV2()
                ? Constants.BeanNames.MEMBER_WORKLOAD_PROCESSOR_V2
                : Constants.BeanNames.MEMBER_WORKLOAD_PROCESSOR;
        return ((Processor<MemberWorkloadQuery, List<MemberWorkloadView>>) context.getBean(beanName,
                Processor.class)).process(query);
    }
}