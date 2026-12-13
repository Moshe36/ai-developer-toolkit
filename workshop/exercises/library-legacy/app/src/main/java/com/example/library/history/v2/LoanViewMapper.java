package com.example.library.history.v2;

import com.example.library.domain.Loan;
import com.example.library.dto.LoanResponse;

public interface LoanViewMapper {

    LoanResponse toResponse(Loan loan);
}
