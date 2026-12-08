package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@AutoConfigureMockMvc
class LostCopyTest {

    @Autowired
    private MockMvc mvc;

    private long create(String url, String json) throws Exception {
        var request = post(url);
        if (!json.isEmpty()) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        String body = mvc.perform(request).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return Long.parseLong(body.replaceAll(".*?\"id\":(\\d+).*", "$1"));
    }

    private void checkout(long copy, long member) throws Exception {
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isOk());
    }

    @Test
    void lostCopyIsRetiredChargedAndShownInHistory() throws Exception {
        long member = create("/members", "{\"name\":\"Lou\",\"email\":\"lost1@example.com\"}");
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long copy = create("/books/" + book + "/copies", "");
        checkout(copy, member);

        mvc.perform(post("/copies/" + copy + "/lost")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETIRED"))
                .andExpect(jsonPath("$.memberId").doesNotExist());
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.balance").value(15.0))
                .andExpect(jsonPath("$.blocked").value(true));
        mvc.perform(get("/members/" + member + "/loans")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].lost").value(true))
                .andExpect(jsonPath("$[0].replacementFee").value(15.0))
                .andExpect(jsonPath("$[0].lateFee").value(0.0))
                .andExpect(jsonPath("$[0].returnedAt").isNotEmpty());
        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(jsonPath("$[0].lost").value(true));

        mvc.perform(post("/copies/" + copy + "/lost")).andExpect(status().isConflict());
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isConflict());
    }

    @Test
    void onlyCheckedOutCopyCanBeLost() throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long copy = create("/books/" + book + "/copies", "");
        mvc.perform(post("/copies/" + copy + "/lost")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_CHECKED_OUT"));
        mvc.perform(post("/copies/9999/lost")).andExpect(status().isNotFound());
    }

    @Test
    void lostCopyFreesLoanSlotAndDoesNotCountAsLoanOrFeeFreeBorrow() throws Exception {
        long member = create("/members", "{\"name\":\"Lou\",\"email\":\"lost2@example.com\"}");
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long copy = create("/books/" + book + "/copies", "");
        checkout(copy, member);
        mvc.perform(post("/copies/" + copy + "/lost")).andExpect(status().isOk());
        mvc.perform(get("/copies/overdue")).andExpect(jsonPath("$.length()").value(0));

        long other = create("/books/" + book + "/copies", "");
        mvc.perform(post("/copies/" + other + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_FEE_LIMIT_REACHED"));
        mvc.perform(post("/members/" + member + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":15.00}")).andExpect(status().isCreated());
        checkout(other, member);
    }

    @Test
    void lostCopyDoesNotPassToReservationQueue() throws Exception {
        long member = create("/members", "{\"name\":\"Lou\",\"email\":\"lost3@example.com\"}");
        long waiting = create("/members", "{\"name\":\"Wes\",\"email\":\"lost4@example.com\"}");
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long copy = create("/books/" + book + "/copies", "");
        checkout(copy, member);
        create("/books/" + book + "/reservations", "{\"memberId\":" + waiting + "}");

        mvc.perform(post("/copies/" + copy + "/lost")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETIRED"))
                .andExpect(jsonPath("$.heldForMemberId").doesNotExist());
        mvc.perform(get("/books/" + book + "/reservations/" + waiting)).andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(1));
    }
}
