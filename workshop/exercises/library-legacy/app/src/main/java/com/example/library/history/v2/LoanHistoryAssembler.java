package com.example.library.history.v2;

import java.util.List;

import com.example.library.dto.LoanResponse;
import com.example.library.mapper.LoanMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Reads loan history and maps it to views; reader and mapper both follow {@code library.history.v2-enabled}. */
@Component
@Transactional(readOnly = true)
public class LoanHistoryAssembler {

    private final LoanHistoryReadFacade reads;
    private final LoanViewMapper legacyMapper;
    private final LoanViewMapper v2Mapper;
    private final boolean v2Enabled;

    @Autowired
    public LoanHistoryAssembler(LoanHistoryReadFacade reads, LoanMapper legacyMapper, LoanViewMapperV2 v2Mapper,
            @Value("${library.history.v2-enabled:false}") boolean v2Enabled) {
        this.reads = reads;
        this.legacyMapper = legacyMapper;
        this.v2Mapper = v2Mapper;
        this.v2Enabled = v2Enabled;
    }

    public List<LoanResponse> assemble(LoanHistoryQuery query) {
        LoanViewMapper mapper = v2Enabled ? v2Mapper : legacyMapper;
        return reads.read(query).stream().map(mapper::toResponse).toList();
    }
}
