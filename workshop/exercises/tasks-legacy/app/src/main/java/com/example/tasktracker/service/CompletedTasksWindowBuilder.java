package com.example.tasktracker.service;

import java.time.Instant;

public class CompletedTasksWindowBuilder {

    private Instant from;
    private Instant to;

    public CompletedTasksWindowBuilder from(Instant from) {
        this.from = from;
        return this;
    }

    public CompletedTasksWindowBuilder to(Instant to) {
        this.to = to;
        return this;
    }

    public CompletedTasksWindow build() {
        CompletedTasksWindow window = new CompletedTasksWindow();
        window.setFrom(from);
        window.setTo(to);
        return window;
    }
}
