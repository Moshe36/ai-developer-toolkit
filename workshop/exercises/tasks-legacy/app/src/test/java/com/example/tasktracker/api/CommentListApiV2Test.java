package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.comment-v2=true")
class CommentListApiV2Test extends CommentListApiTest {
}
