package com.example.tasktracker.event;

public record MemberEmailChangedEvent(Long memberId, String previousEmail, String newEmail) {
}
