package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.member-wip-limit-v2=true")
class MemberWipLimitApiV2Test extends MemberWipLimitApiTest {
}