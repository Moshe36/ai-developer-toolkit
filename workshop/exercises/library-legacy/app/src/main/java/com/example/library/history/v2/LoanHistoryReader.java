package com.example.library.history.v2;

import java.util.List;

import com.example.library.domain.Loan;

/** Reads loan history, newest checkout first; unknown copies and members give 404. */
public interface LoanHistoryReader {

    List<Loan> read(LoanHistoryQuery query);
}
