package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.member-name-v2=true")
class MemberNameApiV2Test extends MemberNameApiTest {
}