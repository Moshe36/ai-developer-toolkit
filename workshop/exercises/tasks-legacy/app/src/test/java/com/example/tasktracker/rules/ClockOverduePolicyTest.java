package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.TaskStatus;

class ClockOverduePolicyTest {

    private final OverduePolicy policy = new ClockOverduePolicy(
            Clock.fixed(Instant.parse("2026-12-03T08:51:59.450Z"), ZoneOffset.UTC));

    @Test
    void overdueOnlyBeforeStartOfUtcDay() {
        assertThat(policy.isOverdue(Instant.parse("2026-12-02T23:59:59.999Z"), TaskStatus.TODO)).isTrue();
        assertThat(policy.isOverdue(Instant.parse("2026-12-03T00:00:00Z"), TaskStatus.TODO)).isFalse();
    }

    @Test
    void neverOverdueWhenDoneOrWithoutDueDate() {
        assertThat(policy.isOverdue(Instant.parse("2026-01-01T00:00:00Z"), TaskStatus.DONE)).isFalse();
        assertThat(policy.isOverdue(null, TaskStatus.IN_PROGRESS)).isFalse();
    }
}
