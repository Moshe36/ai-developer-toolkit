package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.TaskStatus;

class OverduePolicyV2Test {

    private final Instant dueDate = Instant.parse("2026-12-02T23:59:59.999Z");

    @Test
    void v2UsesTheBoundaryProvider() {
        OverdueBoundaryProvider boundary = mock(OverdueBoundaryProvider.class);
        when(boundary.startOfCurrentDay()).thenReturn(Instant.parse("2026-12-03T00:00:00Z"));
        OverduePolicy policy = new BoundaryOverduePolicyV2(boundary);

        assertThat(policy.isOverdue(dueDate, TaskStatus.TODO)).isTrue();
        assertThat(policy.isOverdue(Instant.parse("2026-12-03T00:00:00Z"), TaskStatus.TODO)).isFalse();
        assertThat(policy.isOverdue(dueDate, TaskStatus.DONE)).isFalse();
        assertThat(policy.isOverdue(null, TaskStatus.IN_PROGRESS)).isFalse();
    }

    @Test
    void switchingPolicyAlwaysUsesTheOriginalBean() {
        ApplicationContext context = mock(ApplicationContext.class);
        OverduePolicy legacy = mock(OverduePolicy.class);
        OverduePolicy v2 = mock(OverduePolicy.class);
        when(context.getBean(Constants.BeanNames.OVERDUE_POLICY, OverduePolicy.class)).thenReturn(legacy);
        when(context.getBean(Constants.BeanNames.OVERDUE_POLICY_V2, OverduePolicy.class)).thenReturn(v2);
        when(legacy.isOverdue(dueDate, TaskStatus.TODO)).thenReturn(false);
        when(v2.isOverdue(dueDate, TaskStatus.TODO)).thenReturn(true);

        assertThat(new SwitchingOverduePolicy(new OverduePolicyFactory(new OverduePolicyRegistry(context))).isOverdue(dueDate, TaskStatus.TODO)).isFalse();
    }
}
