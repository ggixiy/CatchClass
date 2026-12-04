package com.catchclass.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import com.catchclass.TestcontainersConfiguration;

/**
 * Основа для інтеграційних тестів: повний контекст застосунку, справжня база PostgreSQL
 * у контейнері Testcontainers і HTTP-запити через MockMvc. Реєстрація виконується з різних
 * IP-адрес, щоб тести не впиралися в обмеження частоти запитів автентифікації.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {

    protected static final String PASSWORD = "Passw0rd!";

    @Autowired
    protected MockMvc mockMvc;

    protected static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }

    protected String register(String email, String displayName) throws Exception {
        String body = """
                {"email":"%s","displayName":"%s","password":"%s"}
                """.formatted(email, displayName, PASSWORD);
        String response = mockMvc.perform(post("/api/auth/register")
                        .with(request -> {
                            request.setRemoteAddr(randomClientAddress());
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    private static String randomClientAddress() {
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        return "10.%d.%d.%d".formatted(random.nextInt(256), random.nextInt(256), random.nextInt(1, 255));
    }

    protected static MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected static String meetingJson(String title, String startTime, int durationMinutes,
                                        String password, boolean waitingRoom) {
        return """
                {"title":"%s","description":null,"startTime":"%s","durationMinutes":%d,
                 "recurrence":"NONE","recurrenceEndsAt":null,"requirePassword":%b,
                 "password":%s,"waitingRoomEnabled":%b,"courseId":null}
                """.formatted(title, startTime, durationMinutes, password != null,
                password == null ? "null" : "\"" + password + "\"", waitingRoom);
    }

    protected static String read(String json, String path) {
        Object value = JsonPath.read(json, path);
        return value == null ? null : value.toString();
    }
}
