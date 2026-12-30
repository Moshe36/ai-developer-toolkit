package com.example.library.history.v2;

import com.example.library.domain.Loan;
import com.example.library.dto.LoanResponse;
import com.example.library.latefee.LateFeeUtils;

import org.springframework.stereotype.Component;

/** V2 view mapper: same loan view as the legacy mapper, with the fee shown through {@link LateFeeUtils#displayFee}. */
@Component
public class LoanViewMapperV2 implements LoanViewMapper {

    @Override
    public LoanResponse toResponse(Loan loan) {
        return new LoanResponse(loan.getId(), loan.getCopyId(), loan.getMemberId(), loan.getCheckedOutAt(),
                loan.getDueAt(), loan.getReturnedAt(), LateFeeUtils.displayFee(loan), loan.isLost(),
                loan.getReplacementFee(), loan.getCondition());
    }
}
