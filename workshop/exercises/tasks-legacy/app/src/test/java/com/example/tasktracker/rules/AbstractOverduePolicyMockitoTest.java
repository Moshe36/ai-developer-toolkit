package com.example.tasktracker.rules;

import java.time.Instant;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
abstract class AbstractOverduePolicyMockitoTest {

    protected static final Instant NOW = Instant.parse("2026-12-10T13:45:00Z");
    protected static final Instant START_OF_TODAY = Instant.parse("2026-12-10T00:00:00Z");
}
