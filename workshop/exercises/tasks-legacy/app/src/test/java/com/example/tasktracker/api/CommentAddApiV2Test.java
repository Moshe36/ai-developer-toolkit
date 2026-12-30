package com.example.tasktracker.api;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.features.comment-v2=true")
class CommentAddApiV2Test extends CommentAddApiTest {
}
