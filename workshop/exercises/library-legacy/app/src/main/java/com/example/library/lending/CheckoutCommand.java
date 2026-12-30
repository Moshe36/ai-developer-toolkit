package com.example.library.lending;

public record CheckoutCommand(Long copyId, Long memberId, Long loanDays) {

    public CheckoutCommand(Long copyId, Long memberId) {
        this(copyId, memberId, null);
    }
}
