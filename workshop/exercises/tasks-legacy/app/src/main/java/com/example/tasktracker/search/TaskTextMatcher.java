package com.example.tasktracker.search;

import com.example.tasktracker.domain.Task;

public interface TaskTextMatcher {

    boolean matches(Task task, String searchText);
}
