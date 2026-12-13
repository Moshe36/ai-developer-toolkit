package com.example.library.summary;

import java.time.Clock;
import java.time.Instant;

import com.example.library.domain.Member;
import com.example.library.lending.Processor;
import com.example.library.repository.MemberRepository;
import com.example.library.service.AbstractBaseEntityServiceImpl;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MemberSummaryServiceImpl extends AbstractBaseEntityServiceImpl<Member, Long>
        implements MemberSummaryService {

    private final Processor<MemberSummaryCommand, MemberSummaryView> processor;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public MemberSummaryServiceImpl(MemberRepository repository,
            Processor<MemberSummaryCommand, MemberSummaryView> processor, ApplicationEventPublisher events,
            Clock clock) {
        super(repository, MemberSummaryConstants.ENTITY_NAME);
        this.processor = processor;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public MemberSummaryView summarize(Long memberId) {
        Member member = getRequired(memberId);
        MemberSummaryView view = processor.process(new MemberSummaryCommand(member, Instant.now(clock)));
        events.publishEvent(new MemberSummaryComputedEvent(view.memberId(), member.getType(), view.copiesOnLoan(),
                view.overdueCopies(), view.loansRemaining()));
        return view;
    }
}
