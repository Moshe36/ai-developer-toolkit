package com.example.tasktracker.service;

import java.time.LocalDate;

import com.example.tasktracker.domain.Task;

public interface CompletionDayResolver {

    LocalDate resolve(Task task);
}
