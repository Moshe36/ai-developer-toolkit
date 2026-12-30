package com.example.library.service.removal;

import com.example.library.domain.CopyStatus;
import com.example.library.domain.Member;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;
import com.example.library.repository.CopyRepository;

import org.springframework.stereotype.Component;

@Component
public class NoCheckedOutCopiesRemovalRule implements MemberRemovalRule {

    private final CopyRepository copies;

    public NoCheckedOutCopiesRemovalRule(CopyRepository copies) {
        this.copies = copies;
    }

    public static StateConflictException hasCheckedOutCopies() {
        return new StateConflictException(ErrorCode.MEMBER_HAS_CHECKED_OUT_COPIES,
                "A member who has copies checked out cannot be removed.", null);
    }

    @Override
    public void verify(Member member) {
        if (copies.existsByMemberIdAndStatus(member.getId(), CopyStatus.CHECKED_OUT)) {
            throw hasCheckedOutCopies();
        }
    }
}
