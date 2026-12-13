package com.example.tasktracker.web.dto;

public record MemberOverdueView(Long memberId, String name, long overdue) {
}
