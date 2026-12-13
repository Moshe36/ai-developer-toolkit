package com.example.library.overdue.adapter.in.web;

import java.util.List;

import com.example.library.dto.OverdueCopyResponse;
import com.example.library.mapper.OverdueMapper;
import com.example.library.overdue.port.in.OverdueReportUseCase;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Inbound adapter: translates the report use case result into the REST view. */
@Component
@Transactional(readOnly = true)
public class OverdueReportWebAdapter {

    private final OverdueReportUseCase useCase;
    private final OverdueMapper mapper;

    public OverdueReportWebAdapter(OverdueReportUseCase useCase, OverdueMapper mapper) {
        this.useCase = useCase;
        this.mapper = mapper;
    }

    public List<OverdueCopyResponse> handle() {
        return useCase.produceReport().stream().map(mapper::toResponse).toList();
    }
}
