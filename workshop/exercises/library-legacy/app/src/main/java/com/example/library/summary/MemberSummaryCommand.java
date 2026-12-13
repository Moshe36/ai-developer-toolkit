package com.example.library.summary;

import java.time.Instant;

import com.example.library.domain.Member;

public record MemberSummaryCommand(Member member, Instant now) {
}
