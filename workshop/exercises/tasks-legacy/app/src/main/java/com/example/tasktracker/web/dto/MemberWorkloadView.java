package com.example.tasktracker.web.dto;

public record MemberWorkloadView(Long memberId, String name, long open, long done) {
}