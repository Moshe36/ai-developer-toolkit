package com.example.tasktracker.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AddCommentRequest(
        @NotNull(message = "must not be null") Long authorId,
        @NotBlank(message = "must not be blank") String text) {
}
