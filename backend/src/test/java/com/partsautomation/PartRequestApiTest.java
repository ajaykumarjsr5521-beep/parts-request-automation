package com.partsautomation;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.partsautomation.repo.PartRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PartRequestApiTest {

    @Autowired MockMvc mvc;
    @Autowired PartRequestRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private String body(String part, int qty, String price, String site) {
        return """
            {"partNumber":"%s","description":"test","quantity":%d,"unitPrice":%s,"supplier":"ACME","site":"%s"}
            """.formatted(part, qty, price, site);
    }

    private long createHeld() throws Exception {
        var result = mvc.perform(post("/api/requests").contentType(MediaType.APPLICATION_JSON)
                        .content(body("XX-0000", 1, "100.00", "Pune")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NEEDS_REVIEW"))
                .andReturn();
        return Long.parseLong(result.getResponse().getContentAsString().replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    @Test
    void createsAndAutoApprovesRoutineRequest() throws Exception {
        mvc.perform(post("/api/requests").contentType(MediaType.APPLICATION_JSON)
                        .content(body(" gt-flt-3002 ", 4, "1450.00", "Chennai")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.partNumber").value("GT-FLT-3002"))
                .andExpect(jsonPath("$.status").value("AUTO_APPROVED"))
                .andExpect(jsonPath("$.total").value(5800.00));
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        mvc.perform(post("/api/requests").contentType(MediaType.APPLICATION_JSON)
                        .content(body("GT-FLT-3002", 0, "1450.00", "Chennai")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reviewerApprovesHeldRequest() throws Exception {
        long id = createHeld();
        mvc.perform(patch("/api/requests/" + id + "/review").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\",\"reviewer\":\"Planner\",\"comment\":\"New part, ok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void rejectingNeedsAComment() throws Exception {
        long id = createHeld();
        mvc.perform(patch("/api/requests/" + id + "/review").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REJECTED\",\"reviewer\":\"Planner\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cannotReviewTwice() throws Exception {
        long id = createHeld();
        var approve = "{\"status\":\"APPROVED\",\"reviewer\":\"Planner\",\"comment\":\"ok\"}";
        mvc.perform(patch("/api/requests/" + id + "/review").contentType(MediaType.APPLICATION_JSON).content(approve))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/requests/" + id + "/review").contentType(MediaType.APPLICATION_JSON).content(approve))
                .andExpect(status().isConflict());
    }

    @Test
    void unknownRequestIsNotFound() throws Exception {
        mvc.perform(patch("/api/requests/999999/review").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\",\"reviewer\":\"Planner\",\"comment\":\"ok\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void batchImportAndDashboardSummary() throws Exception {
        var batch = "[" + body("GT-FLT-3002", 10, "1450.00", "Chennai") + ","
                + body("GT-FLT-3002", 5, "1450.00", "Pune") + ","
                + body("GR-RLY-6120", 3, "41000.00", "Chennai") + "]";
        mvc.perform(post("/api/requests/batch").contentType(MediaType.APPLICATION_JSON).content(batch))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(3)));
        mvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequests").value(3))
                .andExpect(jsonPath("$.byStatus.AUTO_APPROVED").value(2))
                .andExpect(jsonPath("$.byStatus.NEEDS_REVIEW").value(1))
                .andExpect(jsonPath("$.automationRatePercent").value(66.7))
                .andExpect(jsonPath("$.topParts[0].partNumber").value("GT-FLT-3002"))
                .andExpect(jsonPath("$.topParts[0].quantity").value(15));
        mvc.perform(get("/api/requests").param("status", "NEEDS_REVIEW"))
                .andExpect(jsonPath("$", hasSize(1)));
    }
}
