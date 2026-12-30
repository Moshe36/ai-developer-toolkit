package com.example.library;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class Loan {

    static final BigDecimal FEE_PER_DAY = new BigDecimal("0.25");
    static final BigDecimal MAX_FEE = new BigDecimal("10.00");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Copy copy;

    // Plain id rather than a relation: the record must outlive the member.
    private Long memberId;

    private Instant checkedOutAt;

    private Instant dueAt;

    private Instant returnedAt;

    // Null while on loan, and for loans returned before late fees existed.
    private BigDecimal lateFee;

    private boolean lost;

    // Condition recorded at return; null while on loan and for lost loans.
    @Enumerated(EnumType.STRING)
    @Column(name = "return_condition")
    private CopyCondition returnCondition;

    // Charged when the copy is reported lost; null otherwise.
    private BigDecimal replacementFee;

    protected Loan() {
    }

    public Loan(Copy copy, Long memberId, Instant checkedOutAt, Instant dueAt) {
        this.copy = copy;
        this.memberId = memberId;
        this.checkedOutAt = checkedOutAt;
        this.dueAt = dueAt;
    }

    public void complete(Instant when, CopyCondition condition) {
        this.returnedAt = when;
        this.returnCondition = condition;
        this.lateFee = lateFeeFor(dueAt, when);
    }

    public void markLost(Instant when, BigDecimal fee) {
        this.returnedAt = when;
        this.lateFee = BigDecimal.ZERO.setScale(2);
        this.lost = true;
        this.replacementFee = fee;
    }

    public CopyCondition getReturnCondition() {
        return returnCondition;
    }

    public boolean isLost() {
        return lost;
    }

    public BigDecimal getReplacementFee() {
        return replacementFee;
    }

    static BigDecimal lateFeeFor(Instant due, Instant returned) {
        long days = Math.max(0, Duration.between(due, returned).toDays());
        return FEE_PER_DAY.multiply(BigDecimal.valueOf(days)).min(MAX_FEE).setScale(2);
    }

    public void extend(Instant newDue) {
        this.dueAt = newDue;
    }

    public Long getId() {
        return id;
    }

    public Copy getCopy() {
        return copy;
    }

    public Long getMemberId() {
        return memberId;
    }

    public Instant getCheckedOutAt() {
        return checkedOutAt;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public Instant getReturnedAt() {
        return returnedAt;
    }

    public BigDecimal getLateFee() {
        if (returnedAt == null) {
            return null;
        }
        return lateFee == null ? BigDecimal.ZERO.setScale(2) : lateFee;
    }
}
