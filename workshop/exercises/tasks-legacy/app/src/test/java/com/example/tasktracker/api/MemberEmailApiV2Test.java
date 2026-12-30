package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.member-email-v2=true")
class MemberEmailApiV2Test extends MemberEmailApiTest {
}
