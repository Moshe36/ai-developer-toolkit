package com.example.library.service.memberupdate;

import com.example.library.domain.Member;

public record MemberUpdateCommand(Long memberId, Member changes) {
}
