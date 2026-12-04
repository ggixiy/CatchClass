package com.catchclass.integration;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** Інтеграційні тести планування занять. */
class MeetingApiIntegrationTest extends IntegrationTestSupport {

    @Test
    void createdMeetingAppearsInSchedule() throws Exception {
        String token = register(uniqueEmail("teacher"), "Викладач");

        mockMvc.perform(authorized(json(post("/api/meetings"),
                        meetingJson("Консультація", "2030-03-04T10:00:00Z", 60, "ABC123", true)), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publicId").value(matchesPattern("\\d{9}")))
                .andExpect(jsonPath("$.password").value("ABC123"))
                .andExpect(jsonPath("$.waitingRoomEnabled").value(true));

        mockMvc.perform(authorized(get("/api/meetings")
                        .param("from", "2030-03-01T00:00:00Z")
                        .param("to", "2030-04-01T00:00:00Z"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Консультація"));
    }

    @Test
    void overlappingMeetingIsRejected() throws Exception {
        String token = register(uniqueEmail("teacher"), "Викладач");
        mockMvc.perform(authorized(json(post("/api/meetings"),
                        meetingJson("Лекція", "2030-05-06T10:00:00Z", 90, null, false)), token))
                .andExpect(status().isCreated());

        mockMvc.perform(authorized(json(post("/api/meetings"),
                        meetingJson("Практика", "2030-05-06T11:00:00Z", 60, null, false)), token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("schedule_conflict"));
    }

    @Test
    void meetingThatStartsAfterPreviousEndsIsAccepted() throws Exception {
        String token = register(uniqueEmail("teacher"), "Викладач");
        mockMvc.perform(authorized(json(post("/api/meetings"),
                        meetingJson("Лекція", "2030-06-03T10:00:00Z", 90, null, false)), token))
                .andExpect(status().isCreated());

        mockMvc.perform(authorized(json(post("/api/meetings"),
                        meetingJson("Практика", "2030-06-03T11:30:00Z", 60, null, false)), token))
                .andExpect(status().isCreated());
    }

    @Test
    void invalidMeetingDataIsRejected() throws Exception {
        String token = register(uniqueEmail("teacher"), "Викладач");

        mockMvc.perform(authorized(json(post("/api/meetings"),
                        meetingJson("", "2030-07-01T10:00:00Z", 2, null, false)), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation_failed"));
    }
}
