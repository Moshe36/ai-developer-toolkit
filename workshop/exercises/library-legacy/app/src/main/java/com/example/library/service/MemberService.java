package com.example.library.service;

import com.example.library.domain.Member;

public interface MemberService extends EntityService<Member, Long> {

    Member create(Member member);

    Member update(Long memberId, Member changes);

    void remove(Long memberId);

    Member getForShare(Long memberId);

    Member getForUpdate(Long memberId);
}
