package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.common.Constants;

class OverduePolicyFactoryTest {

    @Test
    void activePolicyIsTheOriginalClockPolicy() {
        ApplicationContext context = mock(ApplicationContext.class);
        OverduePolicy original = mock(OverduePolicy.class);
        when(context.getBean(Constants.BeanNames.OVERDUE_POLICY, OverduePolicy.class)).thenReturn(original);
        OverduePolicyFactory factory = new OverduePolicyFactory(new OverduePolicyRegistry(context));

        assertThat(factory.activePolicyName()).isEqualTo("clockOverduePolicy");
        assertThat(factory.activePolicy()).isSameAs(original);

        verify(context).getBean(Constants.BeanNames.OVERDUE_POLICY, OverduePolicy.class);
        verifyNoMoreInteractions(context);
    }

    @Test
    void registryLooksPoliciesUpByName() {
        ApplicationContext context = mock(ApplicationContext.class);
        OverduePolicy v2 = mock(OverduePolicy.class);
        when(context.getBean(Constants.BeanNames.OVERDUE_POLICY_V2, OverduePolicy.class)).thenReturn(v2);

        assertThat(new OverduePolicyRegistry(context).lookup(Constants.BeanNames.OVERDUE_POLICY_V2)).isSameAs(v2);
    }
}
