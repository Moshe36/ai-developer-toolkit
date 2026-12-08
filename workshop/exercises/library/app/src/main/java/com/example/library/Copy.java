package com.example.library;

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
public class Copy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Book book;

    @Enumerated(EnumType.STRING)
    private CopyStatus status = CopyStatus.AVAILABLE;

    @ManyToOne(fetch = FetchType.LAZY)
    private Member borrower;

    private Instant checkedOutAt;

    private Instant dueAt;

    private int renewals;

    @Enumerated(EnumType.STRING)
    @Column(name = "copy_condition")
    private CopyCondition condition = CopyCondition.GOOD;

    @ManyToOne(fetch = FetchType.LAZY)
    private Member heldFor;

    private Instant holdExpiresAt;

    protected Copy() {
    }

    public Copy(Book book) {
        this.book = book;
    }

    public void checkOut(Member member, Instant when, Instant due) {
        this.status = CopyStatus.CHECKED_OUT;
        this.borrower = member;
        this.checkedOutAt = when;
        this.dueAt = due;
        this.heldFor = null;
        this.holdExpiresAt = null;
        this.renewals = 0;
    }

    public void renew(Instant newDue) {
        this.dueAt = newDue;
        this.renewals++;
    }

    public void giveBack() {
        this.status = CopyStatus.AVAILABLE;
        this.borrower = null;
        this.checkedOutAt = null;
        this.dueAt = null;
        this.renewals = 0;
    }

    public void giveBack(CopyCondition returnedCondition) {
        giveBack();
        this.condition = returnedCondition;
    }

    public void hold(Member member, Instant until) {
        this.status = CopyStatus.HELD;
        this.heldFor = member;
        this.holdExpiresAt = until;
    }

    public void release() {
        this.status = CopyStatus.AVAILABLE;
        this.heldFor = null;
        this.holdExpiresAt = null;
    }

    public void retire() {
        this.status = CopyStatus.RETIRED;
    }

    public void markLost() {
        giveBack();
        this.status = CopyStatus.RETIRED;
    }

    public boolean isRetired() {
        return status == CopyStatus.RETIRED;
    }

    public boolean isAvailable() {
        return status == CopyStatus.AVAILABLE;
    }

    public Long getId() {
        return id;
    }

    public Book getBook() {
        return book;
    }

    public CopyStatus getStatus() {
        return status;
    }

    public Member getBorrower() {
        return borrower;
    }

    public Instant getCheckedOutAt() {
        return checkedOutAt;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public Member getHeldFor() {
        return heldFor;
    }

    public Instant getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public CopyCondition getCondition() {
        return condition;
    }

    public int getRenewals() {
        return renewals;
    }
}
