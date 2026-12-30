package com.example.library.overdue;

import java.util.List;

public interface OverdueService {

    List<OverdueEntry> findOverdue();
}
