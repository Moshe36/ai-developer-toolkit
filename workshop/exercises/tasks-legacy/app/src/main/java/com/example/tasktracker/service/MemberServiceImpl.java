package com.example.tasktracker.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.aspect.AuditedMemberChange;
import com.example.tasktracker.aspect.AuditedMemberRead;
import com.example.tasktracker.common.Constants;
import com.example.tasktracker.common.EmailUtils;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.event.MemberEmailChangedEvent;
import com.example.tasktracker.event.MemberNameChangedEvent;
import com.example.tasktracker.event.MemberWipLimitChangedEvent;
import com.example.tasktracker.exception.EmailTakenException;
import com.example.tasktracker.mapper.MemberMapper;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.web.dto.CreateMemberRequest;
import com.example.tasktracker.web.dto.MemberView;
import com.example.tasktracker.wip.WipLimitPolicy;

@Service
@Transactional
public class MemberServiceImpl extends AbstractBaseEntityServiceImpl<Member, Long> implements MemberService {

    private final MemberRepository memberRepository;
    private final MemberMapper memberMapper;
    private final ApplicationEventPublisher events;
    private final WipLimitPolicy wipLimitPolicy;

    public MemberServiceImpl(MemberRepository memberRepository, MemberMapper memberMapper) {
        this(memberRepository, memberMapper, event -> {
        });
    }

    public MemberServiceImpl(MemberRepository memberRepository, MemberMapper memberMapper,
            ApplicationEventPublisher events) {
        this(memberRepository, memberMapper, events, () -> Constants.Limits.DEFAULT_MAX_IN_PROGRESS_PER_MEMBER);
    }

    @Autowired
    public MemberServiceImpl(MemberRepository memberRepository, MemberMapper memberMapper,
            ApplicationEventPublisher events, WipLimitPolicy wipLimitPolicy) {
        super(memberRepository, Constants.EntityNames.MEMBER);
        this.memberRepository = memberRepository;
        this.memberMapper = memberMapper;
        this.events = events;
        this.wipLimitPolicy = wipLimitPolicy;
    }

    @Override
    public MemberView create(CreateMemberRequest request) {
        String emailKey = EmailUtils.toKey(request.email());
        if (memberRepository.existsByEmailKey(emailKey)) {
            throw new EmailTakenException(request.email());
        }
        Member member = new Member();
        member.setName(request.name());
        member.setWipLimit(wipLimitPolicy.defaultLimit());
        MemberEmailHelper.applyEmail(member, request.email());
        return persistUniqueEmail(member, request.email());
    }

    @Override
    public MemberView changeEmail(Long id, String email) {
        MemberEmailValidator.validate(email);
        Member member = findOrThrow(id, Constants.Fields.MEMBER_ID);
        String emailKey = EmailUtils.toKey(email);
        if (memberRepository.existsByEmailKeyAndIdNot(emailKey, id)) {
            throw new EmailTakenException(email);
        }
        String previousEmail = member.getEmail();
        MemberEmailHelper.applyEmail(member, email);
        MemberView view = persistUniqueEmail(member, email);
        events.publishEvent(new MemberEmailChangedEvent(id, previousEmail, email));
        return view;
    }

    private MemberView persistUniqueEmail(Member member, String email) {
        try {
            return memberMapper.toView(persist(member));
        } catch (DataIntegrityViolationException e) {
            throw new EmailTakenException(email);
        }
    }

    @Override
    @AuditedMemberChange(operation = Constants.Operations.MEMBER_NAME_CHANGE)
    public MemberView changeName(Long id, String name) {
        MemberNameValidator.validate(name);
        Member member = findOrThrow(id, Constants.Fields.MEMBER_ID);
        String previousName = member.getName();
        member.setName(name);
        MemberView view = memberMapper.toView(persist(member));
        events.publishEvent(new MemberNameChangedEvent(id, previousName, name));
        return view;
    }

    @Override
    @AuditedMemberChange(operation = Constants.Operations.MEMBER_WIP_LIMIT_CHANGE)
    public MemberView changeWipLimit(Long id, int wipLimit) {
        MemberWipLimitValidator.validate(wipLimit);
        Member member = findOrThrow(id, Constants.Fields.MEMBER_ID);
        int previousLimit = member.getWipLimit();
        member.setWipLimit(wipLimit);
        MemberView view = memberMapper.toView(persist(member));
        events.publishEvent(new MemberWipLimitChangedEvent(id, previousLimit, wipLimit));
        return view;
    }
    @Override
    @Transactional(readOnly = true)
    public List<MemberView> list() {
        return findAllOrderedById().stream().map(memberMapper::toView).toList();
    }

    @Override
    @AuditedMemberRead(operation = Constants.Operations.MEMBER_LOOKUP)
    @Transactional(readOnly = true)
    public MemberView get(Long id) {
        return memberMapper.toView(findOrThrow(id, null));
    }

    @Override
    @Transactional(readOnly = true)
    public Member requireMember(Long id) {
        return requireMember(id, Constants.Fields.MEMBER_ID);
    }

    @Override
    @Transactional(readOnly = true)
    public Member requireMember(Long id, String field) {
        return findOrThrow(id, field);
    }
}




