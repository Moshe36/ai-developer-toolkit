package com.example.library.mapper;

import java.math.BigDecimal;

import com.example.library.domain.Member;
import com.example.library.dto.MemberRequest;
import com.example.library.dto.MemberResponse;
import com.example.library.membership.ExpiresAtText;
import com.example.library.membership.MembershipExpiryPolicy;
import com.example.library.membertype.MemberTypeResolving;

import org.springframework.stereotype.Component;

@Component
public class MemberMapper {

    private final MemberTypeResolving typeResolver;
    private final MembershipExpiryPolicy expiryPolicy;

    public MemberMapper(MemberTypeResolving typeResolver, MembershipExpiryPolicy expiryPolicy) {
        this.typeResolver = typeResolver;
        this.expiryPolicy = expiryPolicy;
    }

    /** A missing {@code expiresAt} stays {@code null}: the service decides between the default and the current one. */
    public Member toEntity(MemberRequest request) {
        Member member = new Member();
        member.setName(request.name());
        member.setEmail(request.email());
        member.setType(typeResolver.resolve(request.type()));
        if (request.expiresAt() != null) {
            member.setExpiresAt(expiryPolicy.requireFuture(ExpiresAtText.parse(request.expiresAt())));
        }
        return member;
    }

    public MemberResponse toResponse(Member member, boolean blocked, BigDecimal balance) {
        return new MemberResponse(member.getId(), member.getName(), member.getEmail(), blocked, balance,
                member.getType().name(), member.getExpiresAt());
    }
}
