package com.example.tasktracker.event;

public record MemberNameChangedEvent(Long memberId, String previousName, String newName) {
}
