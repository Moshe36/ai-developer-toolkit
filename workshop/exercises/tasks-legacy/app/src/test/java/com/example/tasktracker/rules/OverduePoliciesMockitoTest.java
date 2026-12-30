package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.TaskStatus;

class OverduePoliciesMockitoTest extends AbstractOverduePolicyMockitoTest {

    @Mock
    private OverdueBoundaryProvider boundaryProvider;
    @Mock
    private ApplicationContext context;
    @Mock
    private OverduePolicy first;
    @Mock
    private OverduePolicy second;

    @Test
    void v2PolicyComparesAgainstTheBoundaryFromTheProvider() {
        when(boundaryProvider.startOfCurrentDay()).thenReturn(START_OF_TODAY);
        BoundaryOverduePolicyV2 policy = new BoundaryOverduePolicyV2(boundaryProvider);

        assertThat(policy.isOverdue(START_OF_TODAY.minusSeconds(1), TaskStatus.TODO)).isTrue();
        assertThat(policy.isOverdue(START_OF_TODAY, TaskStatus.TODO)).isFalse();
    }

    @Test
    void v2PolicyIgnoresDoneTasksAndMissingDatesWithoutAskingForTheBoundary() {
        BoundaryOverduePolicyV2 policy = new BoundaryOverduePolicyV2(boundaryProvider);

        assertThat(policy.isOverdue(Instant.EPOCH, TaskStatus.DONE)).isFalse();
        assertThat(policy.isOverdue(null, TaskStatus.TODO)).isFalse();

        verifyNoInteractions(boundaryProvider);
    }

    @Test
    void clockPolicyUsesStartOfTheUtcDayOfTheClock() {
        java.time.Clock clock = java.time.Clock.fixed(NOW, java.time.ZoneOffset.UTC);
        ClockOverduePolicy policy = new ClockOverduePolicy(clock);

        assertThat(policy.isOverdue(START_OF_TODAY.minusMillis(1), TaskStatus.IN_PROGRESS)).isTrue();
        assertThat(policy.isOverdue(START_OF_TODAY, TaskStatus.IN_PROGRESS)).isFalse();
        assertThat(policy.isOverdue(START_OF_TODAY.minusMillis(1), TaskStatus.DONE)).isFalse();
        assertThat(policy.isOverdue(null, TaskStatus.TODO)).isFalse();
    }

    @Test
    void switchingPolicyDelegatesToOriginal() {
        when(context.getBean(Constants.BeanNames.OVERDUE_POLICY, OverduePolicy.class)).thenReturn(first);
        when(first.isOverdue(Instant.EPOCH, TaskStatus.TODO)).thenReturn(true);

        assertThat(new SwitchingOverduePolicy(new OverduePolicyFactory(new OverduePolicyRegistry(context)))
                .isOverdue(Instant.EPOCH, TaskStatus.TODO)).isTrue();

        verifyNoInteractions(second);
    }
}
