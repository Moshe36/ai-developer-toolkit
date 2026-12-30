package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.description-v2=true")
class TaskDueDateCreateApiV2Test extends TaskDueDateCreateApiTest {
}
