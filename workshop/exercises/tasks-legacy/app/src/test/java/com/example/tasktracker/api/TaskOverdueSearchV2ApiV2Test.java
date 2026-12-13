package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {"tasktracker.features.overdue-v2=true", "tasktracker.features.search-v2=true"})
class TaskOverdueSearchV2ApiV2Test extends TaskOverdueApiTest {
}
