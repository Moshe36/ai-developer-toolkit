package com.example.tasktracker.web.dto;

public record MemberView(Long id, String name, String email, int wipLimit) {
}