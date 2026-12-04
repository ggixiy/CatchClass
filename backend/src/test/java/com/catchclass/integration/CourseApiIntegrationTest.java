package com.catchclass.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** Інтеграційні тести створення курсу й приєднання до нього за кодом запрошення. */
class CourseApiIntegrationTest extends IntegrationTestSupport {

    @Test
    void studentJoinsCourseByInviteCode() throws Exception {
        String teacherToken = register(uniqueEmail("teacher"), "Викладач");
        String studentToken = register(uniqueEmail("student"), "Студент");

        String course = mockMvc.perform(authorized(json(post("/api/courses"),
                        "{\"title\":\"Програмна інженерія\",\"description\":\"Курсова робота\"}"), teacherToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.owner").value(true))
                .andReturn().getResponse().getContentAsString();
        String code = read(course, "$.inviteCode");

        mockMvc.perform(authorized(json(post("/api/courses/join"), "{\"code\":\"%s\"}".formatted(code)), studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Програмна інженерія"))
                .andExpect(jsonPath("$.owner").value(false));
    }

    @Test
    void unknownInviteCodeIsRejected() throws Exception {
        String studentToken = register(uniqueEmail("student"), "Студент");

        mockMvc.perform(authorized(json(post("/api/courses/join"), "{\"code\":\"ZZZZZZZZ\"}"), studentToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("invalid_invite_code"));
    }
}
