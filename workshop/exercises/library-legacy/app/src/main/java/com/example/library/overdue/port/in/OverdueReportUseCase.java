package com.example.library.overdue.port.in;

import java.util.List;

import com.example.library.overdue.OverdueEntry;

/** Inbound port: produces the report of checked-out copies that are past their due date. */
public interface OverdueReportUseCase {

    List<OverdueEntry> produceReport();
}
