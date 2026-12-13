package com.example.library.history;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.library.constants.ConditionConstants;
import com.example.library.domain.CopyCondition;
import com.example.library.domain.Loan;
import com.example.library.service.EntityService;

public interface LoanHistoryService extends EntityService<Loan, Long> {

    Loan open(Long copyId, Long memberId, Instant checkedOutAt, Instant dueAt);

    Loan extend(Long copyId, Instant dueAt);

    default Loan close(Long copyId, Instant returnedAt) {
        return close(copyId, returnedAt, ConditionConstants.DEFAULT_CONDITION);
    }

    /** Closes the open loan of the copy, recording the condition the copy came back in. */
    Loan close(Long copyId, Instant returnedAt, CopyCondition condition);

    /** Closes the open loan of the copy as lost: no late fee, the replacement fee recorded, never changed afterwards. */
    Loan markLost(Long copyId, Instant reportedAt, BigDecimal replacementFee);

    /** Every loan of the copy, newest checkout first; retired copies included. Unknown copies give 404. */
    List<Loan> listForCopy(Long copyId);

    /** Every loan of the member, newest checkout first, including returned ones. Unknown members give 404. */
    List<Loan> listForMember(Long memberId);
}
