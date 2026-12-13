package com.example.tasktracker.web.dto;

public record ErrorResponse(String code, String message, String field) {
}
