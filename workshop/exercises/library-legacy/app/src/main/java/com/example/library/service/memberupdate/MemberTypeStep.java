package com.example.library.service.memberupdate;

import com.example.library.constants.MemberTypeConstants;
import com.example.library.exception.InvalidFieldException;

/** The replacement always carries a type; the mapper has already turned a missing one into the default. */
public class MemberTypeStep implements MemberUpdateStep {

    @Override
    public MemberUpdateCommand apply(MemberUpdateCommand command) {
        if (command.changes().getType() == null) {
            throw new InvalidFieldException(MemberTypeConstants.FIELD, MemberTypeConstants.INVALID_TYPE_MESSAGE);
        }
        return command;
    }
}
