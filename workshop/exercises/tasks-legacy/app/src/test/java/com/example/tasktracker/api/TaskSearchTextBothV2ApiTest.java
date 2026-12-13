package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {"tasktracker.features.search-v2=true",
        "tasktracker.features.search-text-v2=true"})
class TaskSearchTextBothV2ApiTest extends TaskSearchTextApiTest {
}
