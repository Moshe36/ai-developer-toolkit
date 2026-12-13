package com.example.tasktracker.event;

public record OverdueByMemberReportedEvent(int memberCount, long overdueTasks, long unassignedOverdue) {
}
