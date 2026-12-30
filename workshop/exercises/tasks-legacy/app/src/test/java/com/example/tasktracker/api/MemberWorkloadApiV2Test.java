package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.member-workload-v2=true")
class MemberWorkloadApiV2Test extends MemberWorkloadApiTest {
}