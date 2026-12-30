package com.example.tasktracker.wip;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.repository.MemberRepository;

@Component
public class RepositoryMemberWipLimitResolver implements MemberWipLimitResolver {

    private final MemberRepository memberRepository;

    public RepositoryMemberWipLimitResolver(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public int limitOf(Long memberId) {
        return memberRepository.findWipLimitById(memberId)
                .orElseThrow(() -> new NotFoundException(Constants.EntityNames.MEMBER, memberId,
                        Constants.Fields.MEMBER_ID));
    }
}