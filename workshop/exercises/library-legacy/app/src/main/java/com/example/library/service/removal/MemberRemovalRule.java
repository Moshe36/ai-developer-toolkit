package com.example.library.service.removal;

import com.example.library.domain.Member;

public interface MemberRemovalRule {

    void verify(Member member);
}
