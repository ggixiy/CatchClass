package com.catchclass.integration;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/** Інтеграційні тести реєстрації та входу до системи. */
class AuthApiIntegrationTest extends IntegrationTestSupport {

    @Test
    void registrationReturnsTokenAndSetsRefreshCookie() throws Exception {
        String body = """
                {"email":"%s","displayName":"Анна","password":"%s"}
                """.formatted(uniqueEmail("register"), PASSWORD);

        mockMvc.perform(json(post("/api/auth/register"), body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refreshToken=")));
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String email = uniqueEmail("duplicate");
        register(email, "Анна");
        String body = """
                {"email":"%s","displayName":"Інша Анна","password":"%s"}
                """.formatted(email, PASSWORD);

        mockMvc.perform(json(post("/api/auth/register"), body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("user_already_exists"));
    }

    @Test
    void loginWithCorrectPasswordSucceeds() throws Exception {
        String email = uniqueEmail("login");
        register(email, "Анна");
        String body = """
                {"email":"%s","password":"%s"}
                """.formatted(email, PASSWORD);

        mockMvc.perform(json(post("/api/auth/login"), body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()));
    }

    @Test
    void loginIsBlockedAfterFiveFailedAttempts() throws Exception {
        String email = uniqueEmail("bruteforce");
        register(email, "Анна");
        String wrong = """
                {"email":"%s","password":"Wrong-pass1!"}
                """.formatted(email);

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(json(post("/api/auth/login"), wrong))
                    .andExpect(status().isUnauthorized());
        }
        String correct = """
                {"email":"%s","password":"%s"}
                """.formatted(email, PASSWORD);
        mockMvc.perform(json(post("/api/auth/login"), correct))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void protectedEndpointRequiresToken() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().is4xxClientError());
    }
}
