package com.example.library.lending;

import com.example.library.domain.Copy;
import com.example.library.event.LendingEvent;
import com.example.library.service.CopyService;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RetireProcessor implements Processor<RetireCommand, Copy> {

    private final CopyService copyService;
    private final CopyTransitionRules rules;
    private final ApplicationEventPublisher events;

    public RetireProcessor(CopyService copyService, CopyTransitionRules rules, ApplicationEventPublisher events) {
        this.copyService = copyService;
        this.rules = rules;
        this.events = events;
    }

    @Override
    @Transactional
    public Copy process(RetireCommand command) {
        Copy copy = copyService.getForUpdate(command.copyId());
        copy.setStatus(rules.apply(LendingAction.RETIRE, copy));
        Copy saved = copyService.save(copy);
        events.publishEvent(new LendingEvent(LendingAction.RETIRE, saved.getId(), null));
        return saved;
    }
}
