package com.example.library.service.memberupdate;

import com.example.library.constants.MemberConstants;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;
import com.example.library.repository.MemberRepository;

/** An email may be kept by its own member but not taken from another one. */
public class EmailOwnershipStep implements MemberUpdateStep {

    private final MemberRepository repository;

    public EmailOwnershipStep(MemberRepository repository) {
        this.repository = repository;
    }

    public static StateConflictException alreadyUsed() {
        return new StateConflictException(ErrorCode.EMAIL_ALREADY_USED,
                "A member with this email address already exists.", MemberConstants.FIELD_EMAIL);
    }

    @Override
    public MemberUpdateCommand apply(MemberUpdateCommand command) {
        if (repository.existsByEmailKeyAndIdNot(command.changes().getEmailKey(), command.memberId())) {
            throw alreadyUsed();
        }
        return command;
    }
}
