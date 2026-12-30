package com.example.library.pickup;

import org.springframework.stereotype.Component;

@Component
public class HeldCopyMapper {

    public HeldCopyResponse toResponse(HeldCopyEntry entry) {
        return new HeldCopyResponse(entry.copy().getBook().getId(), entry.copy().getBook().getTitle(),
                entry.copy().getId(), entry.copy().getHeldForMemberId(), entry.memberName(),
                entry.copy().getHoldExpiresAt());
    }
}
