package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.member-lookup-v2=true")
class MemberLookupApiV2Test extends MemberLookupApiTest {
}
