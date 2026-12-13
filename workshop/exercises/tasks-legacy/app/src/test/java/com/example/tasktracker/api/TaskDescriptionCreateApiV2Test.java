package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.description-v2=true")
class TaskDescriptionCreateApiV2Test extends TaskDescriptionCreateApiTest {
}