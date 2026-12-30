package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.overdue-v2=true")
class TaskOverdueApiV2Test extends TaskOverdueApiTest {
}
