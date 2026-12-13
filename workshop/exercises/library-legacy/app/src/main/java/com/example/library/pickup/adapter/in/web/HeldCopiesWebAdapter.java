package com.example.library.pickup.adapter.in.web;

import java.util.List;

import com.example.library.pickup.HeldCopyMapper;
import com.example.library.pickup.HeldCopyResponse;
import com.example.library.pickup.port.in.HeldCopiesUseCase;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Inbound adapter: translates the use case result into the REST view. */
@Component
@Transactional(readOnly = true)
public class HeldCopiesWebAdapter {

    private final HeldCopiesUseCase useCase;
    private final HeldCopyMapper mapper;

    public HeldCopiesWebAdapter(HeldCopiesUseCase useCase, HeldCopyMapper mapper) {
        this.useCase = useCase;
        this.mapper = mapper;
    }

    public List<HeldCopyResponse> handle() {
        return useCase.produceList().stream().map(mapper::toResponse).toList();
    }
}
