package com.example.library.service.memberupdate;

public interface MemberUpdateStep {

    MemberUpdateCommand apply(MemberUpdateCommand command);
}
