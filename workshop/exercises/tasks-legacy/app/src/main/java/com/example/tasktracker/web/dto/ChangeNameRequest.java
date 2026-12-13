package com.example.tasktracker.web.dto;

import jakarta.validation.constraints.NotBlank;

public record ChangeNameRequest(
        @NotBlank(message = "must not be blank") String name) {
}
