package com.example.tasktracker.event;

public record MemberWipLimitChangedEvent(Long memberId, int previousLimit, int newLimit) {
}