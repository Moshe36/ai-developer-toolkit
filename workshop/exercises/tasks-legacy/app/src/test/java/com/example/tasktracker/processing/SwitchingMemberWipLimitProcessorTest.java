package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.MemberWipLimitCommand;
import com.example.tasktracker.web.dto.MemberView;

class SwitchingMemberWipLimitProcessorTest {

    private final ApplicationContext context = mock(ApplicationContext.class);
    private final MemberView fromOriginal = new MemberView(1L, "Ada", "a@example.com", 2);
    private final MemberView fromV2 = new MemberView(1L, "Ada", "a@example.com", 3);

    @SuppressWarnings("unchecked")
    private Processor<MemberWipLimitCommand, MemberView> returning(MemberView view) {
        Processor<MemberWipLimitCommand, MemberView> p = mock(Processor.class);
        when(p.process(org.mockito.ArgumentMatchers.any())).thenReturn(view);
        return p;
    }

    @Test
    void usesOriginalWhenFlagIsOffAndV2WhenOn() {
        Processor<MemberWipLimitCommand, MemberView> original = returning(fromOriginal);
        Processor<MemberWipLimitCommand, MemberView> v2 = returning(fromV2);
        when(context.getBean("memberWipLimitProcessor", Processor.class)).thenReturn(original);
        when(context.getBean("memberWipLimitProcessorV2", Processor.class)).thenReturn(v2);
        MemberWipLimitCommand command = new MemberWipLimitCommand(1L, 3);

        assertThat(new SwitchingMemberWipLimitProcessor(new FeatureProperties(false), context).process(command))
                .isSameAs(fromOriginal);
        assertThat(new SwitchingMemberWipLimitProcessor(
                new FeatureProperties(false, false, false, false, false, false, false, false, true), context)
                .process(command)).isSameAs(fromV2);
    }
}