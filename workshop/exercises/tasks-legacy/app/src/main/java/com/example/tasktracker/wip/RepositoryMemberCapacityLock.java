package com.example.tasktracker.wip;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.repository.MemberRepository;

@Component
public class RepositoryMemberCapacityLock implements MemberCapacityLock {

    private final MemberRepository memberRepository;

    public RepositoryMemberCapacityLock(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Override
    @Transactional
    public void acquire(Long memberId) {
        memberRepository.findByIdForUpdate(memberId);
    }
}