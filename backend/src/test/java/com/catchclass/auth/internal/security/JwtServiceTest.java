package com.catchclass.auth.internal.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.catchclass.auth.internal.config.AuthProperties;

/** Модульні тести створення й перевірки JWT-токенів доступу. */
class JwtServiceTest {

    private static final String SECRET = "test-only-jwt-secret-for-automated-tests-0123456789";

    private static JwtService service(String secret, Duration ttl) {
        return new JwtService(new AuthProperties(secret, ttl, Duration.ofDays(30), Duration.ofHours(1)));
    }

    @Test
    void parsesTokenItGenerated() {
        JwtService jwt = service(SECRET, Duration.ofMinutes(15));
        UUID userId = UUID.randomUUID();

        JwtService.ParsedToken parsed = jwt.parse(jwt.generateAccessToken(userId, "anna@example.com"));

        assertThat(parsed).isNotNull();
        assertThat(parsed.userId()).isEqualTo(userId);
        assertThat(parsed.email()).isEqualTo("anna@example.com");
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() {
        JwtService other = service("another-secret-that-is-also-long-enough-0123456789", Duration.ofMinutes(15));
        String token = other.generateAccessToken(UUID.randomUUID(), "anna@example.com");

        assertThat(service(SECRET, Duration.ofMinutes(15)).parse(token)).isNull();
    }

    @Test
    void rejectsModifiedToken() {
        JwtService jwt = service(SECRET, Duration.ofMinutes(15));
        String token = jwt.generateAccessToken(UUID.randomUUID(), "anna@example.com");
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");

        assertThat(jwt.parse(tampered)).isNull();
    }

    @Test
    void rejectsExpiredToken() {
        JwtService jwt = service(SECRET, Duration.ofSeconds(-60));
        String token = jwt.generateAccessToken(UUID.randomUUID(), "anna@example.com");

        assertThat(jwt.parse(token)).isNull();
    }

    @Test
    void rejectsGarbage() {
        assertThat(service(SECRET, Duration.ofMinutes(15)).parse("not-a-jwt")).isNull();
    }

    @Test
    void reportsTtlInSeconds() {
        assertThat(service(SECRET, Duration.ofMinutes(15)).accessTokenTtlSeconds()).isEqualTo(900);
    }
}
