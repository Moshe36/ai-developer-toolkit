package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.CompletedDayCount;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.mapper.CompletedTasksMapper;
import com.example.tasktracker.web.dto.CompletedDayView;
import com.example.tasktracker.web.dto.CompletedTasksView;

class CompletedTasksCalculatorTest {

    private final CompletedTasksCalculator calculator = new CompletedTasksCalculator(new CompletedTasksMapper(),
            new UtcCompletionDayResolver());

    private Task completedAt(String instant) {
        Task task = new Task();
        task.setCompletedAt(instant == null ? null : Instant.parse(instant));
        return task;
    }

    @Test
    void everyDayIsListedWithZeroWhenNothingWasCompleted() {
        List<CompletedDayCount> rows = calculator.calculateRows(LocalDate.parse("2026-03-01"),
                LocalDate.parse("2026-03-03"), List.of());
        assertThat(rows).extracting(CompletedDayCount::getDate)
                .containsExactly(LocalDate.parse("2026-03-01"), LocalDate.parse("2026-03-02"),
                        LocalDate.parse("2026-03-03"));
        assertThat(rows).extracting(CompletedDayCount::getCompleted).containsExactly(0L, 0L, 0L);
    }

    @Test
    void tasksAreBucketedByUtcDayAndTasksWithoutCompletionTimeAreSkipped() {
        CompletedTasksQuery query = new CompletedTasksQuery(LocalDate.parse("2026-03-01"),
                LocalDate.parse("2026-03-02"), null);
        CompletedTasksView view = calculator.calculate(query, List.of(completedAt("2026-03-01T23:59:59.999Z"),
                completedAt("2026-03-02T00:00:00Z"), completedAt("2026-03-02T05:00:00Z"), completedAt(null),
                completedAt("2026-03-09T05:00:00Z")));
        assertThat(view.total()).isEqualTo(3);
        assertThat(view.days()).containsExactly(new CompletedDayView(LocalDate.parse("2026-03-01"), 1),
                new CompletedDayView(LocalDate.parse("2026-03-02"), 2));
    }
}
