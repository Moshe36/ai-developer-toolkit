package com.example.library.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.Member;
import com.example.library.dto.OverdueCopyResponse;
import com.example.library.overdue.OverdueEntry;

import org.junit.jupiter.api.Test;

class OverdueMapperTest {

    @Test
    void mapsBookCopyMemberAndDays() {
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

        OverdueCopyResponse response = new OverdueMapper().toResponse(new OverdueEntry(copy, 13));

        assertEquals(new OverdueCopyResponse(1L, "Dune", 2L, 3L, "Ada Lovelace",
                Instant.parse("2026-11-20T08:51:55Z"), 13), response);
    }
}
