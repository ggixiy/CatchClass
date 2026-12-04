package com.catchclass.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** Інтеграційні тести приєднання до заняття та роботи кімнати очікування. */
class RoomJoinIntegrationTest extends IntegrationTestSupport {

    private String createMeeting(String hostToken, String start, String password, boolean waitingRoom) throws Exception {
        String response = mockMvc.perform(authorized(json(post("/api/meetings"),
                        meetingJson("Заняття", start, 60, password, waitingRoom)), hostToken))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return read(response, "$.publicId");
    }

    private String join(String token, String publicId, String password) throws Exception {
        String body = password == null
                ? "{\"publicId\":\"%s\"}".formatted(publicId)
                : "{\"publicId\":\"%s\",\"password\":\"%s\"}".formatted(publicId, password);
        return mockMvc.perform(authorized(json(post("/api/rooms/join"), body), token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void guestWaitsForHostThenForApprovalAndIsAdmitted() throws Exception {
        String hostToken = register(uniqueEmail("host"), "Викладач");
        String guestToken = register(uniqueEmail("guest"), "Студент");
        String publicId = createMeeting(hostToken, "2030-09-01T10:00:00Z", "PASS42", true);

        String guestJoin = join(guestToken, publicId, "PASS42");
        String meetingId = read(guestJoin, "$.meetingId");
        assertThat(read(guestJoin, "$.status")).isEqualTo("WAITING_FOR_HOST");

        String hostJoin = join(hostToken, publicId, "PASS42");
        assertThat(read(hostJoin, "$.status")).isEqualTo("ADMITTED");
        assertThat(read(hostJoin, "$.accessToken")).isNotBlank();

        mockMvc.perform(authorized(get("/api/rooms/{id}/status", meetingId), guestToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.accessToken", nullValue()));

        String waiting = mockMvc.perform(authorized(get("/api/rooms/{id}/waiting", meetingId), hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        String guestUserId = read(waiting, "$[0].userId");

        mockMvc.perform(authorized(post("/api/rooms/{id}/admit/{guest}", meetingId, guestUserId), hostToken))
                .andExpect(status().is2xxSuccessful());

        mockMvc.perform(authorized(get("/api/rooms/{id}/status", meetingId), guestToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ADMITTED"))
                .andExpect(jsonPath("$.accessToken", notNullValue()));
    }

    @Test
    void deniedGuestSeesDeniedStatus() throws Exception {
        String hostToken = register(uniqueEmail("host"), "Викладач");
        String guestToken = register(uniqueEmail("guest"), "Студент");
        String publicId = createMeeting(hostToken, "2030-09-02T10:00:00Z", null, true);

        String meetingId = read(join(hostToken, publicId, null), "$.meetingId");
        join(guestToken, publicId, null);
        String waiting = mockMvc.perform(authorized(get("/api/rooms/{id}/waiting", meetingId), hostToken))
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(authorized(post("/api/rooms/{id}/deny/{guest}", meetingId, read(waiting, "$[0].userId")), hostToken))
                .andExpect(status().is2xxSuccessful());

        mockMvc.perform(authorized(get("/api/rooms/{id}/status", meetingId), guestToken))
                .andExpect(jsonPath("$.status").value("DENIED"));
    }

    @Test
    void guestIsAdmittedImmediatelyWhenWaitingRoomIsDisabled() throws Exception {
        String hostToken = register(uniqueEmail("host"), "Викладач");
        String guestToken = register(uniqueEmail("guest"), "Студент");
        String publicId = createMeeting(hostToken, "2030-09-03T10:00:00Z", null, false);

        join(hostToken, publicId, null);
        String guestJoin = join(guestToken, publicId, null);

        assertThat(read(guestJoin, "$.status")).isEqualTo("ADMITTED");
        assertThat(read(guestJoin, "$.accessToken")).isNotBlank();
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        String hostToken = register(uniqueEmail("host"), "Викладач");
        String guestToken = register(uniqueEmail("guest"), "Студент");
        String publicId = createMeeting(hostToken, "2030-09-04T10:00:00Z", "RIGHT1", true);

        mockMvc.perform(authorized(json(post("/api/rooms/join"),
                        "{\"publicId\":\"%s\",\"password\":\"WRONG1\"}".formatted(publicId)), guestToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("invalid_meeting_credentials"));
    }
}
