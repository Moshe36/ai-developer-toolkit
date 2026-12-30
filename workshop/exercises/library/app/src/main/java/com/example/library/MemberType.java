package com.example.library;

public enum MemberType {
    STANDARD(5),
    SENIOR(8),
    STAFF(12);

    private final int loanLimit;

    MemberType(int loanLimit) {
        this.loanLimit = loanLimit;
    }

    public int getLoanLimit() {
        return loanLimit;
    }
}
