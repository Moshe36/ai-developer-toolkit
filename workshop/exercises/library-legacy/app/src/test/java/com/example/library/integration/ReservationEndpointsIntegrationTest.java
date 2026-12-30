package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class ReservationEndpointsIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    private long create(String path, String body) throws Exception {
        String response = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("id").asLong();
    }

    private long member() throws Exception {
        return create("/members", "{\"name\":\"M\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
    }

    private long bookWithCheckedOutCopy() throws Exception {
        long bookId = create("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = create("/books/" + bookId + "/copies", "{}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member() + "}")).andExpect(status().isOk());
        return bookId;
    }

    private ResultActions reserve(long bookId, Object memberId) throws Exception {
        return mvc.perform(post("/books/" + bookId + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}"));
    }

    @Test
    void queueFlowFromReserveToCancel() throws Exception {
        long bookId = bookWithCheckedOutCopy();
        long first = member();
        long second = member();

        reserve(bookId, first).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.memberId").value(first))
                .andExpect(jsonPath("$.createdAt").value("2026-12-03T08:51:55Z"))
                .andExpect(jsonPath("$.position").value(1));
        reserve(bookId, second).andExpect(status().isCreated()).andExpect(jsonPath("$.position").value(2));

        mvc.perform(get("/books/" + bookId + "/reservations")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].memberId").value(first))
                .andExpect(jsonPath("$[1].memberId").value(second));
        mvc.perform(get("/books/" + bookId + "/reservations/" + second)).andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(2));

        mvc.perform(delete("/books/" + bookId + "/reservations/" + first)).andExpect(status().isNoContent());

        mvc.perform(get("/books/" + bookId + "/reservations/" + second)).andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(1));
        mvc.perform(get("/books/" + bookId + "/reservations/" + first)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(delete("/books/" + bookId + "/reservations/" + first)).andExpect(status().isNotFound());
    }

    @Test
    void duplicateAndAvailableCopyAreConflicts() throws Exception {
        long bookId = bookWithCheckedOutCopy();
        long waiting = member();
        reserve(bookId, waiting).andExpect(status().isCreated());

        reserve(bookId, waiting).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_RESERVED"))
                .andExpect(jsonPath("$.field").value("memberId"));

        long freeBook = create("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}");
        create("/books/" + freeBook + "/copies", "{}");
        reserve(freeBook, waiting).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_AVAILABLE"))
                .andExpect(jsonPath("$.field").isEmpty());
    }

    @Test
    void validationAndNotFoundCases() throws Exception {
        long bookId = bookWithCheckedOutCopy();

        mvc.perform(post("/books/" + bookId + "/reservations").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("memberId"));
        reserve(bookId, 999999).andExpect(status().isNotFound());
        reserve(999999, member()).andExpect(status().isNotFound());
        mvc.perform(get("/books/999999/reservations")).andExpect(status().isNotFound());
        mvc.perform(get("/books/" + bookId + "/reservations")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/books/" + bookId + "/reservations/999999")).andExpect(status().isNotFound());
    }

    @Test
    void removingMemberOrBookRemovesReservations() throws Exception {
        long bookId = bookWithCheckedOutCopy();
        long leaving = member();
        long staying = member();
        reserve(bookId, leaving).andExpect(status().isCreated());
        reserve(bookId, staying).andExpect(status().isCreated());

        mvc.perform(delete("/members/" + leaving)).andExpect(status().isNoContent());
        mvc.perform(get("/books/" + bookId + "/reservations")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(staying)).andExpect(jsonPath("$[0].position").value(1));

        long copyless = create("/books", "{\"title\":\"Copyless\",\"author\":\"X\"}");
        reserve(copyless, staying).andExpect(status().isCreated());
        mvc.perform(delete("/books/" + copyless)).andExpect(status().isNoContent());
        mvc.perform(get("/books/" + copyless + "/reservations")).andExpect(status().isNotFound());
    }

    @Test
    void editionHintAndEditionValidation() throws Exception {
        String title = "Edition " + UUID.randomUUID();
        String json = "{\"title\":\"" + title + "\",\"author\":\"A. Author\"";
        long bookId = create("/books", json + ",\"publicationYear\":1990}");
        long copyId = create("/books/" + bookId + "/copies", "{}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member() + "}")).andExpect(status().isOk());
        long otherEdition = create("/books", json + ",\"publicationYear\":2001}");
        long differentBook = create("/books", "{\"title\":\"Other " + title + "\",\"author\":\"A. Author\"}");
        long waiting = member();

        reserve(bookId, waiting).andExpect(status().isCreated())
                .andExpect(jsonPath("$.otherEditionAvailable").value(false));
        mvc.perform(post("/books/" + bookId + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member() + ",\"editionBookId\":" + differentBook + "}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("editionBookId"));
        mvc.perform(post("/books/" + bookId + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member() + ",\"editionBookId\":999999}"))
                .andExpect(status().isNotFound());

        create("/books/" + otherEdition + "/copies", "{}");

        mvc.perform(post("/books/" + bookId + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member() + ",\"editionBookId\":" + otherEdition + "}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.position").value(2))
                .andExpect(jsonPath("$.otherEditionAvailable").value(true));
        mvc.perform(get("/books/" + bookId + "/reservations/" + waiting)).andExpect(status().isOk())
                .andExpect(jsonPath("$.otherEditionAvailable").value(true));
        mvc.perform(get("/books/" + bookId + "/reservations")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].otherEditionAvailable").value(true))
                .andExpect(jsonPath("$[1].otherEditionAvailable").value(true));
    }
}
