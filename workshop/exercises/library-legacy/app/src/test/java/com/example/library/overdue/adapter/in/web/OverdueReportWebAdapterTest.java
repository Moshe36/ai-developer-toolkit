package com.example.library.overdue.adapter.in.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.Member;
import com.example.library.dto.OverdueCopyResponse;
import com.example.library.mapper.OverdueMapper;
import com.example.library.overdue.OverdueEntry;
import com.example.library.overdue.port.in.OverdueReportUseCase;

import org.junit.jupiter.api.Test;

class OverdueReportWebAdapterTest {

    @Test
    void mapsEveryReportEntryToAResponseInOrder() {
        Book book = new Book();
        book.setId(1L);
        book.setTitle("Dune");
        Member member = new Member();
        member.setId(3L);
        member.setName("Ada Lovelace");
        Copy copy = new Copy();
        copy.setId(2L);
        copy.setBook(book);
        copy.setMember(member);
        copy.setDueAt(Instant.parse("2026-11-20T08:51:55Z"));
        OverdueEntry entry = new OverdueEntry(copy, 13);
        OverdueReportUseCase useCase = mock(OverdueReportUseCase.class);
        when(useCase.produceReport()).thenReturn(List.of(entry));
        OverdueMapper mapper = new OverdueMapper();

        List<OverdueCopyResponse> result = new OverdueReportWebAdapter(useCase, mapper).handle();

        assertEquals(List.of(mapper.toResponse(entry)), result);
    }
}
