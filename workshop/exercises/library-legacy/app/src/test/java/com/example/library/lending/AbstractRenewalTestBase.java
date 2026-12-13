package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.domain.Member;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;

abstract class AbstractRenewalTestBase {

    protected static final Long COPY_ID = 7L;
    protected static final Long BOOK_ID = 3L;
    protected static final Long MEMBER_ID = 9L;

    protected final Instant fixedNow = Instant.parse("2026-12-03T08:51:55Z");
    protected final Clock fixedClock = Clock.fixed(fixedNow, ZoneOffset.UTC);

    protected Copy buildCopy(CopyStatus status, int renewals, Instant dueAt) {
        Book book = new Book();
        book.setId(BOOK_ID);
        Member member = new Member();
        member.setId(MEMBER_ID);
        Copy copy = new Copy();
        copy.setId(COPY_ID);
        copy.setBook(book);
        copy.setStatus(status);
        copy.setRenewals(renewals);
        if (status == CopyStatus.CHECKED_OUT) {
            copy.setMember(member);
            copy.setCheckedOutAt(fixedNow.minusSeconds(86400));
            copy.setDueAt(dueAt);
        }
        return copy;
    }

    protected void assertRefusedWith(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(LibraryException.class,
                e -> assertThat(e.getCode()).isEqualTo(expected));
    }
}
