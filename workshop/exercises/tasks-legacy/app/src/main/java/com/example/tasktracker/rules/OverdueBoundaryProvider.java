package com.example.tasktracker.rules;

import java.time.Instant;

public interface OverdueBoundaryProvider {

    Instant startOfCurrentDay();
}
