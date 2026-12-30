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

/**
 * V2 path, selected with {@code library.condition.processor-v2-enabled=true}: the same return as
 * {@link ReturnProcessor}, with the loan reset done by {@link CopyReturnApplier}.
 */
@Component
@ConditionalOnProperty(name = ConditionConstants.PROCESSOR_V2_ENABLED_PROPERTY, havingValue = "true")
public class ReturnProcessorV2 implements Processor<ReturnCommand, Copy> {

    private final CopyService copyService;
    private final CopyTransitionRules rules;
    private final CopyReturnApplier applier;
    private final ApplicationEventPublisher events;
    private final HoldService holds;
    private final Clock clock;

    public ReturnProcessorV2(CopyService copyService, CopyTransitionRules rules, CopyReturnApplier applier,
            ApplicationEventPublisher events, HoldService holds, Clock clock) {
        this.copyService = copyService;
        this.rules = rules;
        this.applier = applier;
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
        applier.reset(copy, command.condition());
        holds.clear(copy);
        if (!holds.placeHold(copy, Instant.now(clock))) {
            copy.setStatus(resulting);
        }
        Copy saved = copyService.save(copy);
        events.publishEvent(LendingEvent.returned(saved.getId(), previousMemberId, command.condition()));
        return saved;
    }
}
