package com.example.library.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import com.example.library.facade.LibraryFacade;
import com.example.library.pickup.HeldCopyResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LibraryController.class)
class HeldCopiesControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LibraryFacade facade;

    @Test
    void heldListIsReturnedAsJson() throws Exception {
        when(facade.listHeldCopies()).thenReturn(List.of(new HeldCopyResponse(1L, "Dune", 2L, 3L, "Ada Lovelace",
                Instant.parse("2026-12-06T08:51:55Z"))));

        mvc.perform(get("/copies/held"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bookId").value(1))
                .andExpect(jsonPath("$[0].bookTitle").value("Dune"))
                .andExpect(jsonPath("$[0].copyId").value(2))
                .andExpect(jsonPath("$[0].memberId").value(3))
                .andExpect(jsonPath("$[0].memberName").value("Ada Lovelace"))
                .andExpect(jsonPath("$[0].holdExpiresAt").value("2026-12-06T08:51:55Z"));
    }

    @Test
    void emptyHeldListIsEmptyArray() throws Exception {
        when(facade.listHeldCopies()).thenReturn(List.of());

        mvc.perform(get("/copies/held")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
}
