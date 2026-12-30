package com.example.library.event;

import com.example.library.condition.ConditionStrategyRegistry;
import com.example.library.constants.ConditionConstants;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyCondition;
import com.example.library.domain.Loan;
import com.example.library.repository.CopyRepository;
import com.example.library.repository.LoanRepository;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * V2 check, switched on with {@code library.condition.listener-v2-enabled=true} and run after
 * {@link ConditionIntegrityListener} ({@code @Order(11)}), which stays on: after a return the condition stored on
 * the newest loan and on the copy must be the one the {@link ConditionStrategyRegistry} knows for the recorded
 * condition. A mismatch aborts the surrounding transaction.
 */
@Component
@ConditionalOnProperty(name = ConditionConstants.LISTENER_V2_ENABLED_PROPERTY, havingValue = "true")
public class ConditionIntegrityListenerV2 extends AbstractReturnIntegrityListener {

    private final CopyRepository copies;
    private final ConditionStrategyRegistry registry;

    public ConditionIntegrityListenerV2(LoanRepository loans, CopyRepository copies,
            ConditionStrategyRegistry registry) {
        super(loans);
        this.copies = copies;
        this.registry = registry;
    }

    @EventListener
    @Order(12)
    public void onLendingEvent(LendingEvent event) {
        if (!isReturn(event)) {
            return;
        }
        CopyCondition expected = event.condition() == null ? ConditionConstants.DEFAULT_CONDITION : event.condition();
        Loan loan = newestLoanOf(event);
        if (!recognises(loan.getCondition(), expected)) {
            throw new IllegalStateException(String.format(ConditionConstants.LOAN_CONDITION_MISMATCH_MESSAGE,
                    loan.getId(), event.copyId(), loan.getCondition(), expected));
        }
        Copy copy = copies.findById(event.copyId()).orElseThrow(
                () -> new IllegalStateException("Copy " + event.copyId() + " is missing after its return."));
        if (!recognises(copy.getCondition(), expected)) {
            throw new IllegalStateException(String.format(ConditionConstants.COPY_CONDITION_MISMATCH_MESSAGE,
                    copy.getId(), copy.getCondition(), expected));
        }
    }

    private boolean recognises(CopyCondition stored, CopyCondition expected) {
        return stored != null
                && registry.find(stored.name()).map(strategy -> strategy.condition() == expected).orElse(false);
    }
}
