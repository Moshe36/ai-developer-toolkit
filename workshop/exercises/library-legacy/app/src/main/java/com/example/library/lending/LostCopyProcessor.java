package com.example.library.lending;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.event.LendingEvent;
import com.example.library.service.CopyService;
import com.example.library.service.MemberService;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reports a checked-out copy lost: the copy leaves circulation as {@code RETIRED} and is not offered to the
 * reservation queue. The loan is closed and the member charged by the listeners of the published {@code LOST} event,
 * in this transaction.
 */
@Component
public class LostCopyProcessor implements Processor<LostCommand, Copy> {

    private final CopyService copyService;
    private final CopyTransitionRules rules;
    private final ApplicationEventPublisher events;
    private final MemberService memberService;

    public LostCopyProcessor(CopyService copyService, CopyTransitionRules rules, ApplicationEventPublisher events,
            MemberService memberService) {
        this.copyService = copyService;
        this.rules = rules;
        this.events = events;
        this.memberService = memberService;
    }

    @Override
    @Transactional
    public Copy process(LostCommand command) {
        Copy copy = copyService.getForUpdate(command.copyId());
        Long borrowerId = copy.getMember() == null ? null : copy.getMember().getId();
        CopyStatus resulting = rules.apply(LendingAction.LOST, copy);
        // Same copy-then-member lock order as checkout, so the replacement fee cannot slip past a concurrent fee-limit check.
        memberService.getForUpdate(borrowerId);
        copy.setStatus(resulting);
        copy.setMember(null);
        copy.setCheckedOutAt(null);
        copy.setDueAt(null);
        copy.setRenewals(0);
        Copy saved = copyService.save(copy);
        events.publishEvent(new LendingEvent(LendingAction.LOST, saved.getId(), borrowerId));
        return saved;
    }
}
