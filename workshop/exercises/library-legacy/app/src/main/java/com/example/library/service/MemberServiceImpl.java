package com.example.library.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.example.library.constants.MemberTypeConstants;
import com.example.library.domain.Member;
import com.example.library.domain.MemberType;
import com.example.library.event.MemberRemovedEvent;
import com.example.library.event.MemberTypeChangedEvent;
import com.example.library.event.MemberUpdatedEvent;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.exception.StateConflictException;
import com.example.library.lending.Processor;
import com.example.library.membership.MembershipExpiryChangedEvent;
import com.example.library.membership.MembershipExpiryPolicy;
import com.example.library.membership.MembershipExpiryPolicyFactory;
import com.example.library.repository.MemberRepository;
import com.example.library.service.memberupdate.EmailOwnershipStep;
import com.example.library.service.memberupdate.MemberUpdateChainFactory;
import com.example.library.service.memberupdate.MemberUpdateCommand;
import com.example.library.service.removal.MemberRemovalRule;
import com.example.library.service.removal.NoCheckedOutCopiesRemovalRule;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberServiceImpl extends AbstractBaseEntityServiceImpl<Member, Long> implements MemberService {

    private final MemberRepository memberRepository;
    private final Processor<MemberUpdateCommand, MemberUpdateCommand> updateChain;
    private final List<MemberRemovalRule> removalRules;
    private final ApplicationEventPublisher events;
    private final MembershipExpiryPolicy expiryPolicy;

    public MemberServiceImpl(MemberRepository repository, ApplicationEventPublisher events,
            List<MemberRemovalRule> removalRules) {
        this(repository, events, removalRules, MembershipExpiryPolicyFactory.forClock(Clock.systemUTC()));
    }

    @Autowired
    public MemberServiceImpl(MemberRepository repository, ApplicationEventPublisher events,
            List<MemberRemovalRule> removalRules, MembershipExpiryPolicy expiryPolicy) {
        super(repository, "Member");
        this.memberRepository = repository;
        this.expiryPolicy = expiryPolicy;
        this.updateChain = MemberUpdateChainFactory.create(repository, expiryPolicy);
        this.removalRules = List.copyOf(removalRules);
        this.events = events;
    }

    @Override
    @Transactional
    public Member create(Member member) {
        String key = member.getEmail().trim().toLowerCase(Locale.ROOT);
        member.setEmailKey(key);
        if (member.getType() == null) {
            member.setType(MemberTypeConstants.DEFAULT_TYPE);
        }
        member.setExpiresAt(member.getExpiresAt() == null ? expiryPolicy.initialExpiry()
                : expiryPolicy.requireFuture(member.getExpiresAt()));
        if (memberRepository.existsByEmailKey(key)) {
            throw emailAlreadyUsed();
        }
        try {
            return memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException e) {
            // a concurrent request registered the same email between the check and the insert
            throw emailAlreadyUsed();
        }
    }

    @Override
    @Transactional
    public Member update(Long memberId, Member changes) {
        Member existing = getRequired(memberId);
        Member validated = updateChain.process(new MemberUpdateCommand(memberId, changes)).changes();
        MemberType previousType = existing.getType();
        Instant previousExpiry = existing.getExpiresAt();
        existing.setName(validated.getName());
        existing.setEmail(validated.getEmail());
        existing.setEmailKey(validated.getEmailKey());
        existing.setType(validated.getType());
        if (validated.getExpiresAt() != null) {
            existing.setExpiresAt(validated.getExpiresAt());
        }
        Member saved;
        try {
            saved = memberRepository.saveAndFlush(existing);
        } catch (DataIntegrityViolationException e) {
            // a concurrent request registered the same email between the check and the update
            throw emailAlreadyUsed();
        }
        events.publishEvent(new MemberUpdatedEvent(saved.getId(), saved.getEmail()));
        if (previousType != saved.getType()) {
            events.publishEvent(new MemberTypeChangedEvent(saved.getId(), previousType, saved.getType()));
        }
        if (!Objects.equals(previousExpiry, saved.getExpiresAt())) {
            events.publishEvent(new MembershipExpiryChangedEvent(saved.getId(), previousExpiry, saved.getExpiresAt()));
        }
        return saved;
    }

    @Override
    @Transactional
    public Member getForShare(Long memberId) {
        return memberRepository.findByIdForShare(memberId)
                .orElseThrow(() -> new ResourceNotFoundException(entityName(), memberId));
    }

    @Override
    @Transactional
    public Member getForUpdate(Long memberId) {
        return memberRepository.findByIdForUpdate(memberId)
                .orElseThrow(() -> new ResourceNotFoundException(entityName(), memberId));
    }

    @Override
    @Transactional
    public void remove(Long memberId) {
        Member member = memberRepository.findByIdForUpdate(memberId)
                .orElseThrow(() -> new ResourceNotFoundException(entityName(), memberId));
        removalRules.forEach(rule -> rule.verify(member));
        try {
            memberRepository.delete(member);
            memberRepository.flush();
        } catch (DataIntegrityViolationException e) {
            // a copy was checked out to the member between the check and the delete; only copies reference a member
            throw NoCheckedOutCopiesRemovalRule.hasCheckedOutCopies();
        }
        events.publishEvent(new MemberRemovedEvent(memberId));
    }

    private StateConflictException emailAlreadyUsed() {
        return EmailOwnershipStep.alreadyUsed();
    }
}

