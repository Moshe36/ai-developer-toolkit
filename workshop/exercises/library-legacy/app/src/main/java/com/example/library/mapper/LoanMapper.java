package com.example.library.mapper;

import java.math.BigDecimal;

import com.example.library.domain.Loan;
import com.example.library.dto.LoanResponse;
import com.example.library.history.v2.LoanViewMapper;
import com.example.library.latefee.LateFeeUtils;

import org.springframework.stereotype.Component;

@Component
public class LoanMapper implements LoanViewMapper {

    @Override
    public LoanResponse toResponse(Loan loan) {
        return new LoanResponse(loan.getId(), loan.getCopyId(), loan.getMemberId(), loan.getCheckedOutAt(),
                loan.getDueAt(), loan.getReturnedAt(), feeOf(loan), loan.isLost(), loan.getReplacementFee(),
                loan.getCondition());
    }

    private BigDecimal feeOf(Loan loan) {
        return LateFeeUtils.displayFee(loan);
    }
}
