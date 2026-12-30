package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;

class DueDateNotInPastRuleTest {

    private static final Instant NOW = Instant.parse("2026-12-03T08:51:59.450Z");
    private final DueDateNotInPastRule rule = new DueDateNotInPastRule(Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void rejectsInstantBeforeNow() {
        assertThatThrownBy(() -> rule.check(NOW.minusMillis(1)))
                .isInstanceOf(ValidationFailedException.class)
                .extracting("field").isEqualTo("dueDate");
    }

    @Test
    void acceptsNowFutureAndNull() {
        assertThatCode(() -> {
            rule.check(NOW);
            rule.check(NOW.plusSeconds(1));
            rule.check(null);
        }).doesNotThrowAnyException();
    }

    @Test
    void chainReturnsTheCheckedValue() {
        assertThat(new TaskDueDateRuleChain(java.util.List.of(rule)).check(NOW)).isEqualTo(NOW);
    }
}
