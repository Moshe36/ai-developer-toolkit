package com.example.library.service.memberupdate;

import java.util.Locale;

import com.example.library.domain.Member;

/** Derives the lower-cased email key that the case-insensitive uniqueness rule compares. */
public class EmailKeyStep implements MemberUpdateStep {

    @Override
    public MemberUpdateCommand apply(MemberUpdateCommand command) {
        Member changes = command.changes();
        changes.setEmailKey(changes.getEmail().trim().toLowerCase(Locale.ROOT));
        return command;
    }
}
