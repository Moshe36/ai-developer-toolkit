package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class CompletedTasksWindowFactoryTest {

    private final CompletedTasksWindowFactory factory = new CompletedTasksWindowFactory();

    @Test
    void windowCoversWholeInclusiveUtcDays() {
        CompletedTasksWindow window = factory.create(
                new CompletedTasksQuery(LocalDate.parse("2026-03-01"), LocalDate.parse("2026-03-03"), null));
        assertThat(window.getFrom()).isEqualTo(Instant.parse("2026-03-01T00:00:00Z"));
        assertThat(window.getTo()).isEqualTo(Instant.parse("2026-03-04T00:00:00Z"));
    }

    @Test
    void singleDayWindowEndsAtNextMidnight() {
        CompletedTasksWindow window = factory.create(
                new CompletedTasksQuery(LocalDate.parse("2026-12-31"), LocalDate.parse("2026-12-31"), 1L));
        assertThat(window.getTo()).isEqualTo(Instant.parse("2027-01-01T00:00:00Z"));
    }
}
