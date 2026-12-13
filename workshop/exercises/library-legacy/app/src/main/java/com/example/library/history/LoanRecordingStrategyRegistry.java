package com.example.library.history;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.example.library.lending.LendingAction;

import org.springframework.stereotype.Component;

/** Looks up the recording strategy for a lending action; actions without one (retire) leave no trace in the history. */
@Component
public class LoanRecordingStrategyRegistry {

    private final Map<LendingAction, LoanRecordingStrategy> strategies = new EnumMap<>(LendingAction.class);

    public LoanRecordingStrategyRegistry(List<LoanRecordingStrategy> available) {
        for (LoanRecordingStrategy strategy : available) {
            if (strategies.put(strategy.handles(), strategy) != null) {
                throw new IllegalStateException("More than one loan recording strategy for " + strategy.handles());
            }
        }
    }

    public Optional<LoanRecordingStrategy> find(LendingAction action) {
        return Optional.ofNullable(strategies.get(action));
    }
}
