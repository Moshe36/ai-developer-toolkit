package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.search-text-v2=true")
class TaskSearchTextMatcherV2ApiTest extends TaskSearchTextApiTest {
}
