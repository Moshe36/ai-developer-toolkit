package com.example.tasktracker.priority;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.config.RuleProperties;
import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.domain.TaskStatus;

class TaskPriorityPolicyTest {

    private final TaskPriorityPolicy policy = new ConfiguredTaskPriorityPolicy(new RuleProperties(null));

    @Test
    void missingRequestedPriorityUsesTheConfiguredDefault() {
        assertThat(policy.resolveForCreation(null)).isEqualTo(TaskPriority.MEDIUM);
        assertThat(new ConfiguredTaskPriorityPolicy(new RuleProperties(Set.of(TaskStatus.DONE), TaskPriority.LOW))
                .resolveForCreation(null)).isEqualTo(TaskPriority.LOW);
    }

    @Test
    void givenPriorityWins() {
        assertThat(policy.resolveForCreation(TaskPriority.HIGH)).isEqualTo(TaskPriority.HIGH);
    }

    @Test
    void storedNullCountsAsMediumEvenWhenTheDefaultIsConfiguredDifferently() {
        TaskPriorityPolicy lowDefault = new ConfiguredTaskPriorityPolicy(
                new RuleProperties(Set.of(TaskStatus.DONE), TaskPriority.LOW));
        assertThat(lowDefault.effective(null)).isEqualTo(TaskPriority.MEDIUM);
        assertThat(lowDefault.effective(TaskPriority.HIGH)).isEqualTo(TaskPriority.HIGH);
    }
}
