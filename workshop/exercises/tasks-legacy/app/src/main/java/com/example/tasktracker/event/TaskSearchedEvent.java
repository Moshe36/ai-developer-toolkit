package com.example.tasktracker.event;

import com.example.tasktracker.service.TaskFilter;

public record TaskSearchedEvent(TaskFilter filter, int resultCount) {
}
