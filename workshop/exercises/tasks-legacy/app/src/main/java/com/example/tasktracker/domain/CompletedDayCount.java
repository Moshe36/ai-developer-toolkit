package com.example.tasktracker.domain;

import java.time.LocalDate;

public class CompletedDayCount {

    private LocalDate date;
    private long completed;

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public long getCompleted() {
        return completed;
    }

    public void setCompleted(long completed) {
        this.completed = completed;
    }
}
