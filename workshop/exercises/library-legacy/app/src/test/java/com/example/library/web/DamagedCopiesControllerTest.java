package com.example.library.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.example.library.domain.CopyCondition;
import com.example.library.domain.CopyStatus;
import com.example.library.dto.CopyResponse;
import com.example.library.facade.LibraryFacade;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LibraryController.class)
class DamagedCopiesControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LibraryFacade facade;

    @Test
    void damagedListIsReturnedAsCopyObjects() throws Exception {
        when(facade.listDamagedCopies()).thenReturn(List.of(new CopyResponse(2L, 1L, CopyStatus.AVAILABLE, null,
                null, null, 0, null, null, CopyCondition.DAMAGED)));

        mvc.perform(get("/copies/damaged")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].bookId").value(1)).andExpect(jsonPath("$[0].condition").value("DAMAGED"));
    }

    @Test
    void emptyDamagedListIsEmptyArray() throws Exception {
        when(facade.listDamagedCopies()).thenReturn(List.of());

        mvc.perform(get("/copies/damaged")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
}