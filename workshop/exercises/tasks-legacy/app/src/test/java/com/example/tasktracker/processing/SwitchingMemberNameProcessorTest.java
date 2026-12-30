package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.MemberNameCommand;
import com.example.tasktracker.web.dto.MemberView;

class SwitchingMemberNameProcessorTest {

    private final ApplicationContext context = mock(ApplicationContext.class);
    private final MemberView fromLegacy = new MemberView(1L, "legacy", "a@example.com", 5);
    private final MemberView fromV2 = new MemberView(2L, "v2", "b@example.com", 5);

    @SuppressWarnings("unchecked")
    private Processor<MemberNameCommand, MemberView> returning(MemberView view) {
        Processor<MemberNameCommand, MemberView> p = mock(Processor.class);
        when(p.process(org.mockito.ArgumentMatchers.any())).thenReturn(view);
        return p;
    }

    @Test
    void usesLegacyWhenFlagIsOffAndV2WhenOn() {
        Processor<MemberNameCommand, MemberView> legacy = returning(fromLegacy);
        Processor<MemberNameCommand, MemberView> v2 = returning(fromV2);
        when(context.getBean("memberNameProcessor", Processor.class)).thenReturn(legacy);
        when(context.getBean("memberNameProcessorV2", Processor.class)).thenReturn(v2);
        MemberNameCommand command = new MemberNameCommand(1L, "Ada");

        assertThat(new SwitchingMemberNameProcessor(new FeatureProperties(false), context).process(command))
                .isSameAs(fromLegacy);
        assertThat(new SwitchingMemberNameProcessor(new FeatureProperties(false, false, false, false, false, true),
                context).process(command)).isSameAs(fromV2);
    }
}