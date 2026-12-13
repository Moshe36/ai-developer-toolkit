package com.example.tasktracker.completion;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;

class ClockCompletionRecorderTest {

    private static final Instant NOW = Instant.parse("2026-12-03T08:51:59.450123Z");
    private final ClockCompletionRecorder recorder = new ClockCompletionRecorder(Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void recordsClockInstantTruncatedToMillisWhenMovingToDone() {
        Task task = new Task();
        assertThat(recorder.record(task, TaskStatus.DONE)).isTrue();
        assertThat(task.getCompletedAt()).isEqualTo(Instant.parse("2026-12-03T08:51:59.450Z"));
    }

    @Test
    void ignoresOtherStatuses() {
        Task task = new Task();
        assertThat(recorder.record(task, TaskStatus.IN_PROGRESS)).isFalse();
        assertThat(recorder.record(task, TaskStatus.TODO)).isFalse();
        assertThat(task.getCompletedAt()).isNull();
    }

    @Test
    void clearRemovesAnExistingCompletionTimeOnly() {
        Task task = new Task();
        assertThat(recorder.clear(task)).isFalse();
        task.setCompletedAt(Instant.parse("2026-01-01T00:00:00Z"));
        assertThat(recorder.clear(task)).isTrue();
        assertThat(task.getCompletedAt()).isNull();
    }

    @Test
    void neverOverwritesAnExistingCompletionTime() {
        Task task = new Task();
        Instant earlier = Instant.parse("2026-01-01T00:00:00Z");
        task.setCompletedAt(earlier);
        assertThat(recorder.record(task, TaskStatus.DONE)).isFalse();
        assertThat(task.getCompletedAt()).isEqualTo(earlier);
    }
}
