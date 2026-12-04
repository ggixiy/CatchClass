package com.catchclass.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.catchclass.integration.IntegrationTestSupport;

/** Інтеграційні тести модуля користувачів: перегляд і зміна профілю. */
class UserModuleTests extends IntegrationTestSupport {

    @Test
    void registeredUserCanReadProfile() throws Exception {
        String email = uniqueEmail("profile");
        String token = register(email, "Анна");

        mockMvc.perform(authorized(get("/api/users/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.displayName").value("Анна"));
    }

    @Test
    void userCanChangeDisplayName() throws Exception {
        String token = register(uniqueEmail("rename"), "Анна");

        mockMvc.perform(authorized(json(put("/api/users/me"), "{\"displayName\":\"Анна Хижняк\"}"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Анна Хижняк"));

        mockMvc.perform(authorized(get("/api/users/me"), token))
                .andExpect(jsonPath("$.displayName").value("Анна Хижняк"));
    }

    @Test
    void blankDisplayNameIsRejected() throws Exception {
        String token = register(uniqueEmail("blank"), "Анна");

        mockMvc.perform(authorized(json(put("/api/users/me"), "{\"displayName\":\" \"}"), token))
                .andExpect(status().isBadRequest());
    }
}
