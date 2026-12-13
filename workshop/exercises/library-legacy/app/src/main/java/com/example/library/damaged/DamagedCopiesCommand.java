package com.example.library.damaged;

import java.time.Instant;

public record DamagedCopiesCommand(Instant requestedAt) {
}