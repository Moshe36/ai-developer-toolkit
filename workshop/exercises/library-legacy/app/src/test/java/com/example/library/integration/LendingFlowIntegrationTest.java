package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class LendingFlowIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    private long createId(String path, String json) throws Exception {
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode node = mapper.readTree(body);
        return node.get("id").asLong();
    }

    private long newMember() throws Exception {
        return createId("/members",
                "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
    }

    private long newCopy() throws Exception {
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        mvc.perform(post("/books/" + bookId + "/copies").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.memberId").isEmpty())
                .andExpect(jsonPath("$.checkedOutAt").isEmpty())
                .andExpect(jsonPath("$.dueAt").isEmpty());
        String list = mvc.perform(get("/books/" + bookId + "/copies")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andReturn().getResponse().getContentAsString();
        return mapper.readTree(list).get(0).get("id").asLong();
    }

    private void checkout(long copyId, long memberId) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
    }

    @Test
    void sixthCheckoutIsRefusedUntilACopyIsReturned() throws Exception {
        long memberId = newMember();
        long[] copies = new long[6];
        for (int i = 0; i < copies.length; i++) {
            copies[i] = newCopy();
        }
        for (int i = 0; i < 5; i++) {
            checkout(copies[i], memberId);
        }

        mvc.perform(post("/copies/" + copies[5] + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOAN_LIMIT_REACHED"))
                .andExpect(jsonPath("$.field").value("memberId"));

        mvc.perform(post("/copies/" + copies[0] + "/return")).andExpect(status().isOk());
        checkout(copies[5], memberId);

        mvc.perform(post("/copies/" + copies[0] + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOAN_LIMIT_REACHED"));
    }

    @Test
    void limitIsPerMemberAndPastLoansDoNotCount() throws Exception {
        long ada = newMember();
        long grace = newMember();
        for (int i = 0; i < 5; i++) {
            long copyId = newCopy();
            checkout(copyId, ada);
            mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
        }
        for (int i = 0; i < 5; i++) {
            checkout(newCopy(), ada);
            checkout(newCopy(), grace);
        }
    }

    @Test
    void fullCheckoutAndReturnCycle() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();

        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHECKED_OUT"))
                .andExpect(jsonPath("$.memberId").value(memberId))
                .andExpect(jsonPath("$.checkedOutAt").value("2026-12-03T08:51:55Z"))
                .andExpect(jsonPath("$.dueAt").value("2026-12-17T08:51:55Z"));

        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_AVAILABLE"))
                .andExpect(jsonPath("$.field").isEmpty());

        mvc.perform(post("/copies/" + copyId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.memberId").isEmpty())
                .andExpect(jsonPath("$.checkedOutAt").isEmpty())
                .andExpect(jsonPath("$.dueAt").isEmpty());

        mvc.perform(post("/copies/" + copyId + "/return"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_CHECKED_OUT"));
    }

    @Test
    void checkoutHonoursRequestedLoanDaysAndReturnClearsDueDate() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();

        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":28}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueAt").value("2026-12-31T08:51:55Z"));
        mvc.perform(post("/copies/" + copyId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueAt").isEmpty());
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueAt").value("2026-12-04T08:51:55Z"));
    }

    @Test
    void copyListShowsDueDateOnlyWhileCheckedOut() throws Exception {
        long memberId = newMember();
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long outId = createId("/books/" + bookId + "/copies", "");
        long inId = createId("/books/" + bookId + "/copies", "");
        long retiredId = createId("/books/" + bookId + "/copies", "");

        mvc.perform(post("/copies/" + outId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":7}")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + retiredId + "/retire")).andExpect(status().isOk());

        mvc.perform(get("/books/" + bookId + "/copies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(outId))
                .andExpect(jsonPath("$[0].dueAt").value("2026-12-10T08:51:55Z"))
                .andExpect(jsonPath("$[1].id").value(inId))
                .andExpect(jsonPath("$[1].dueAt").isEmpty())
                .andExpect(jsonPath("$[2].status").value("RETIRED"))
                .andExpect(jsonPath("$[2].dueAt").isEmpty());
    }

    @Test
    void loanDaysOutsideRangeIsValidationError() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();

        for (String days : new String[] { "0", "29", "-5" }) {
            mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"memberId\":" + memberId + ",\"loanDays\":" + days + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.field").value("loanDays"));
        }
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueAt").value("2026-12-17T08:51:55Z"));
    }

    @Test
    void retiredCopyIsListedFilterableAndRefusesLending() throws Exception {
        long memberId = newMember();
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long keptId = createId("/books/" + bookId + "/copies", "");
        long retiredId = createId("/books/" + bookId + "/copies", "");

        mvc.perform(post("/copies/" + retiredId + "/retire"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETIRED"))
                .andExpect(jsonPath("$.memberId").isEmpty())
                .andExpect(jsonPath("$.checkedOutAt").isEmpty())
                .andExpect(jsonPath("$.dueAt").isEmpty());

        mvc.perform(post("/copies/" + retiredId + "/retire"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_RETIRED"));
        mvc.perform(post("/copies/" + retiredId + "/return"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_RETIRED"));
        mvc.perform(post("/copies/" + retiredId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_RETIRED"));

        mvc.perform(get("/books/" + bookId + "/copies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].status").value("RETIRED"));
        mvc.perform(get("/books/" + bookId + "/copies?includeRetired=false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(keptId));
        mvc.perform(get("/books/" + bookId + "/copies?includeRetired=true"))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/books/" + bookId + "/copies?includeRetired=maybe"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.field").value("includeRetired"));

        mvc.perform(post("/copies/" + keptId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + keptId + "/retire"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_AVAILABLE"));

        mvc.perform(post("/copies/999999/retire")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void duplicateEmailIgnoringCaseIsConflict() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        createId("/members", "{\"name\":\"Ada\",\"email\":\"" + email + "\"}");

        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Other\",\"email\":\"" + email.toUpperCase() + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_USED"))
                .andExpect(jsonPath("$.field").value("email"));
    }

    @Test
    void missingEntitiesAreNotFound() throws Exception {
        mvc.perform(post("/books/999999/copies")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(post("/copies/999999/return")).andExpect(status().isNotFound());

        long copyId = newCopy();
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":999999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
