package com.example.tasktracker.web.dto;

import java.time.LocalDate;
import java.util.List;

public record CompletedTasksView(LocalDate start, LocalDate end, long total, List<CompletedDayView> days) {
}
