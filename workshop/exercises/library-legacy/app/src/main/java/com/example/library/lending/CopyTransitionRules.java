package com.example.library.lending;

import java.util.EnumMap;
import java.util.Map;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Rule table: which copy status each lending action requires, and what the copy becomes afterwards.
 * The table is read from {@link LendingRulesProperties} ({@code library.lending} in application.yml).
 * A retired copy is terminal: every action on it is refused with {@code COPY_RETIRED}, before the
 * per-action rule is consulted.
 */
@Component
public class CopyTransitionRules {

    public record Rule(CopyStatus requiredStatus, CopyStatus resultingStatus, ErrorCode violation, String message) {
    }

    public record Refusal(ErrorCode violation, String message) {
    }

    private final Map<LendingAction, Rule> rules = new EnumMap<>(LendingAction.class);
    private final Map<CopyStatus, Refusal> terminalStatuses = new EnumMap<>(CopyStatus.class);

    public CopyTransitionRules() {
        this(LendingRulesProperties.defaults());
    }

    @Autowired
    public CopyTransitionRules(LendingRulesProperties properties) {
        properties.getActions().forEach((action, rule) -> rules.put(action,
                new Rule(rule.getRequiredStatus(), rule.getResultingStatus(), rule.getViolation(),
                        rule.getMessage())));
        properties.getTerminalStatuses().forEach(
                (status, rule) -> terminalStatuses.put(status, new Refusal(rule.getViolation(), rule.getMessage())));
        for (LendingAction action : LendingAction.values()) {
            if (!rules.containsKey(action)) {
                throw new IllegalStateException("No lending rule configured for action " + action);
            }
        }
    }

    /** The status the action leaves a copy in, without checking the copy. */
    public CopyStatus resultingStatus(LendingAction action) {
        return rules.get(action).resultingStatus();
    }

    public CopyStatus apply(LendingAction action, Copy copy) {
        Refusal refusal = terminalStatuses.get(copy.getStatus());
        if (refusal != null) {
            throw new StateConflictException(refusal.violation(), refusal.message().formatted(copy.getId()), null);
        }
        Rule rule = rules.get(action);
        if (copy.getStatus() != rule.requiredStatus()) {
            throw new StateConflictException(rule.violation(), rule.message().formatted(copy.getId()), null);
        }
        return rule.resultingStatus();
    }
}
