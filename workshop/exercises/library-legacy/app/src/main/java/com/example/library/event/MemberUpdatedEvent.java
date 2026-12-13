package com.example.library.event;

public record MemberUpdatedEvent(Long memberId, String email) {
}
