package com.example.library.lending;

import java.time.Clock;
import java.time.Instant;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.event.LendingEvent;
import com.example.library.service.CopyService;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RenewProcessor implements Processor<RenewCommand, Copy> {

    private final CopyService copyService;
    private final CopyTransitionRules rules;
    private final RenewalPolicy renewalPolicy;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public RenewProcessor(CopyService copyService, CopyTransitionRules rules, RenewalPolicy renewalPolicy,
            Clock clock, ApplicationEventPublisher events) {
        this.copyService = copyService;
        this.rules = rules;
        this.renewalPolicy = renewalPolicy;
        this.clock = clock;
        this.events = events;
    }

    @Override
    @Transactional
    public Copy process(RenewCommand command) {
        Copy copy = copyService.getForUpdate(command.copyId());
        CopyStatus resulting = rules.apply(LendingAction.RENEW, copy);
        renewalPolicy.verifyRenewable(copy, Instant.now(clock));
        copy.setStatus(resulting);
        copy.setDueAt(renewalPolicy.extendedDueAt(copy));
        copy.setRenewals(copy.getRenewals() + 1);
        Copy saved = copyService.save(copy);
        events.publishEvent(
                new LendingEvent(LendingAction.RENEW, saved.getId(), saved.getMember().getId(), saved.getDueAt()));
        return saved;
    }
}