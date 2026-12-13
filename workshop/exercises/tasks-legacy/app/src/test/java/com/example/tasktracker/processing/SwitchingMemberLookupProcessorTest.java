package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.MemberLookupQuery;
import com.example.tasktracker.web.dto.MemberView;

class SwitchingMemberLookupProcessorTest {

    @SuppressWarnings("unchecked")
    private final Processor<MemberLookupQuery, MemberView> original = mock(Processor.class);
    @SuppressWarnings("unchecked")
    private final Processor<MemberLookupQuery, MemberView> second = mock(Processor.class);
    private final ApplicationContext context = mock(ApplicationContext.class);

    @Test
    void picksProcessorByFeatureFlag() {
        MemberLookupQuery query = new MemberLookupQuery(1L);
        MemberView fromOriginal = new MemberView(1L, "Ada", "a@x.io", 5);
        MemberView fromSecond = new MemberView(1L, "Ada", "b@x.io", 5);
        when(context.getBean("memberLookupProcessor", Processor.class)).thenReturn(original);
        when(context.getBean("memberLookupProcessorV2", Processor.class)).thenReturn(second);
        when(original.process(query)).thenReturn(fromOriginal);
        when(second.process(query)).thenReturn(fromSecond);

        assertThat(new SwitchingMemberLookupProcessor(new FeatureProperties(false), context).process(query))
                .isSameAs(fromOriginal);
        assertThat(new SwitchingMemberLookupProcessor(
                new FeatureProperties(false, false, false, false, false, false, true), context).process(query))
                .isSameAs(fromSecond);
    }
}
