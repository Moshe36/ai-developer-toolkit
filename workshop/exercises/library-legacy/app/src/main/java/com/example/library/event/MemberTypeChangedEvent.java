package com.example.library.event;

import com.example.library.domain.MemberType;

public record MemberTypeChangedEvent(Long memberId, MemberType from, MemberType to) {
}
