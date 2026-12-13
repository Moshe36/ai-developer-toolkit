package com.example.tasktracker.web.dto;

import jakarta.validation.constraints.NotBlank;

public record ChangeTitleRequest(@NotBlank(message = "must not be blank") String title) {
}
