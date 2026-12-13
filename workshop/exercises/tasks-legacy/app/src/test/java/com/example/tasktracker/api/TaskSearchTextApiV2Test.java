package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.search-v2=true")
class TaskSearchTextApiV2Test extends TaskSearchTextApiTest {
}
