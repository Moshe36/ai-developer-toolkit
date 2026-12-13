package com.example.library.overdue.application;

import java.util.List;

import com.example.library.overdue.OverdueEntry;
import com.example.library.overdue.OverdueService;
import com.example.library.overdue.port.in.OverdueReportUseCase;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OverdueReportApplicationService implements OverdueReportUseCase {

    private final OverdueService overdueService;

    public OverdueReportApplicationService(OverdueService overdueService) {
        this.overdueService = overdueService;
    }

    @Override
    public List<OverdueEntry> produceReport() {
        return overdueService.findOverdue();
    }
}
