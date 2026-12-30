package com.example.library.mapper;

import com.example.library.dto.OverdueCopyResponse;
import com.example.library.overdue.OverdueEntry;

import org.springframework.stereotype.Component;

@Component
public class OverdueMapper {

    public OverdueCopyResponse toResponse(OverdueEntry entry) {
        return new OverdueCopyResponse(entry.copy().getBook().getId(), entry.copy().getBook().getTitle(),
                entry.copy().getId(), entry.copy().getMember().getId(), entry.copy().getMember().getName(),
                entry.copy().getDueAt(), entry.daysOverdue());
    }
}
