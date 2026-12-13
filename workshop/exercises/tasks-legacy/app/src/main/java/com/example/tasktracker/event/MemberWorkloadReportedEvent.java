package com.example.tasktracker.event;

public record MemberWorkloadReportedEvent(int memberCount, long openTasks) {
}