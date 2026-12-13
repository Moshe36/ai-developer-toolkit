package com.example.library.lending;

import java.time.Clock;
import java.time.Instant;

import com.example.library.constants.ConditionConstants;
import com.example.library.domain.Copy;
import com.example.library.event.LendingEvent;
import com.example.library.hold.HoldService;
import com.example.library.service.CopyService;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = ConditionConstants.PROCESSOR_V2_ENABLED_PROPERTY, havingValue = "false", matchIfMissing = true)
public class ReturnProcessor implements Processor<ReturnCommand, Copy> {

    private final CopyService copyService;
    private final CopyTransitionRules rules;
    private final ApplicationEventPublisher events;
    private final HoldService holds;
    private final Clock clock;

    public ReturnProcessor(CopyService copyService, CopyTransitionRules rules, ApplicationEventPublisher events,
            HoldService holds, Clock clock) {
        this.copyService = copyService;
        this.rules = rules;
        this.events = events;
        this.holds = holds;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Copy process(ReturnCommand command) {
        Copy copy = copyService.getForUpdate(command.copyId());
        Long previousMemberId = copy.getMember() == null ? null : copy.getMember().getId();
        var resulting = rules.apply(LendingAction.RETURN, copy);
        copy.setMember(null);
        copy.setCheckedOutAt(null);
        copy.setDueAt(null);
        copy.setRenewals(0);
        copy.setCondition(command.condition());
        holds.clear(copy);
        if (!holds.placeHold(copy, Instant.now(clock))) {
            copy.setStatus(resulting);
        }
        Copy saved = copyService.save(copy);
        events.publishEvent(LendingEvent.returned(saved.getId(), previousMemberId, command.condition()));
        return saved;
    }
}
