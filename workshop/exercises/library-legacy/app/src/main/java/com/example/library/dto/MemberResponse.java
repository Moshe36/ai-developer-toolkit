package com.example.library.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record MemberResponse(Long id, String name, String email, boolean blocked, BigDecimal balance, String type,
        Instant expiresAt) {
}
