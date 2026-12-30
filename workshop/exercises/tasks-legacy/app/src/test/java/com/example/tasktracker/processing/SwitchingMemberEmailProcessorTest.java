package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.MemberEmailCommand;
import com.example.tasktracker.web.dto.MemberView;

class SwitchingMemberEmailProcessorTest {

    private final ApplicationContext context = mock(ApplicationContext.class);
    private final MemberView fromLegacy = new MemberView(1L, "legacy", "a@example.com", 5);
    private final MemberView fromV2 = new MemberView(2L, "v2", "b@example.com", 5);

    @SuppressWarnings("unchecked")
    private Processor<MemberEmailCommand, MemberView> returning(MemberView view) {
        Processor<MemberEmailCommand, MemberView> p = mock(Processor.class);
        when(p.process(org.mockito.ArgumentMatchers.any())).thenReturn(view);
        return p;
    }

    @Test
    void usesLegacyWhenFlagIsOffAndV2WhenOn() {
        Processor<MemberEmailCommand, MemberView> legacy = returning(fromLegacy);
        Processor<MemberEmailCommand, MemberView> v2 = returning(fromV2);
        when(context.getBean("memberEmailProcessor", Processor.class)).thenReturn(legacy);
        when(context.getBean("memberEmailProcessorV2", Processor.class)).thenReturn(v2);
        MemberEmailCommand command = new MemberEmailCommand(1L, "ada@example.com");

        assertThat(new SwitchingMemberEmailProcessor(new FeatureProperties(false), context).process(command))
                .isSameAs(fromLegacy);
        assertThat(new SwitchingMemberEmailProcessor(new FeatureProperties(false, false, false, false, false,
                false, false, false, false, false, false, true), context).process(command)).isSameAs(fromV2);
    }
}
