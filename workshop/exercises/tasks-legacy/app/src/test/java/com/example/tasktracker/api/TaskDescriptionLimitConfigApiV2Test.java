package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {"tasktracker.limits.max-description-length=5",
        "tasktracker.features.description-v2=true"})
class TaskDescriptionLimitConfigApiV2Test extends TaskDescriptionLimitConfigApiTest {
}