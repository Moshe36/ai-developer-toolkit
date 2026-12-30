package com.example.tasktracker.service;

public record TaskDescriptionCommand(Long taskId, String description) {
}