package com.example.library.overdue;

import com.example.library.domain.Copy;

public record OverdueEntry(Copy copy, long daysOverdue) {
}
