package com.example.tasktracker.service;

import java.time.Instant;

public class CompletedTasksWindow {

    private Instant from;
    private Instant to;

    public Instant getFrom() {
        return from;
    }

    public void setFrom(Instant from) {
        this.from = from;
    }

    public Instant getTo() {
        return to;
    }

    public void setTo(Instant to) {
        this.to = to;
    }
}
