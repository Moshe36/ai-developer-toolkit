package com.example.library.summary;

import com.example.library.domain.MemberType;

/** Strategy answering how many more copies a member may take, given how many are on loan now. */
public interface LoansRemainingCalculator {

    long remaining(long copiesOnLoan);

    /** Same for a member of the given type. */
    long remaining(MemberType type, long copiesOnLoan);
}
