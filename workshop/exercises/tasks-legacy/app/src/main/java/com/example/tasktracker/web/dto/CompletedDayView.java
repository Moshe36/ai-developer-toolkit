package com.example.tasktracker.web.dto;

import java.time.LocalDate;

public record CompletedDayView(LocalDate date, long completed) {
}
