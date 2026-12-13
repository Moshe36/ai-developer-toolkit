package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.task-counts-v2=true")
class TaskCountsReportApiV2Test extends TaskCountsReportApiTest {
}
