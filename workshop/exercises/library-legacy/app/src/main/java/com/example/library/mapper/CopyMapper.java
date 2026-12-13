package com.example.library.mapper;

import com.example.library.domain.Copy;
import com.example.library.dto.CopyResponse;

import org.springframework.stereotype.Component;

@Component
public class CopyMapper {

    public CopyResponse toResponse(Copy copy) {
        Long memberId = copy.getMember() == null ? null : copy.getMember().getId();
        return new CopyResponse(copy.getId(), copy.getBook().getId(), copy.getStatus(), memberId,
                copy.getCheckedOutAt(), copy.getDueAt(), copy.getRenewals(), copy.getHeldForMemberId(),
                copy.getHoldExpiresAt(), copy.getCondition());
    }
}
