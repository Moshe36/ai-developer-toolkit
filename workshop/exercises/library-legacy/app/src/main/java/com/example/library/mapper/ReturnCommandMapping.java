package com.example.library.mapper;

import com.example.library.dto.ReturnRequest;
import com.example.library.lending.ReturnCommand;

/** Turns the optional body of a return request into a {@link ReturnCommand}; implemented by the legacy and V2 mappers. */
public interface ReturnCommandMapping {

    ReturnCommand toCommand(Long copyId, ReturnRequest request);
}
