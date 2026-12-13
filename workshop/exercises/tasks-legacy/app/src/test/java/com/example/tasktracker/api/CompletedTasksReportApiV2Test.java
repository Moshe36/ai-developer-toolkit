package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.completed-tasks-v2=true")
class CompletedTasksReportApiV2Test extends CompletedTasksReportApiTest {
}
