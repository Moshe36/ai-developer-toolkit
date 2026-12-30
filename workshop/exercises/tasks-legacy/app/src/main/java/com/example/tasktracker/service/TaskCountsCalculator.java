package com.example.tasktracker.service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.rules.OverduePolicy;
import com.example.tasktracker.web.dto.TaskCountsView;

@Component
public class TaskCountsCalculator {

    private final OverduePolicy overduePolicy;

    public TaskCountsCalculator(OverduePolicy overduePolicy) {
        this.overduePolicy = overduePolicy;
    }

    public TaskCountsView calculate(List<Task> tasks) {
        Map<TaskStatus, Long> byStatus = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) {
            byStatus.put(status, 0L);
        }
        long unassigned = 0;
        long overdue = 0;
        for (Task task : tasks) {
            byStatus.merge(task.getStatus(), 1L, Long::sum);
            if (task.getAssignee() == null) {
                unassigned++;
            }
            if (overduePolicy.isOverdue(task)) {
                overdue++;
            }
        }
        return new TaskCountsView(byStatus, unassigned, overdue);
    }
}
