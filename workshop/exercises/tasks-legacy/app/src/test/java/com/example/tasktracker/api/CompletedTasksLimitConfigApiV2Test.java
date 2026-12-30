package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = { "tasktracker.reports.max-range-days=7",
        "tasktracker.features.completed-tasks-v2=true" })
class CompletedTasksLimitConfigApiV2Test extends CompletedTasksLimitConfigApiTest {
}
