package com.catchclass.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Модульні тести механізму обмеження кількості спроб (захист від перебору). */
class AttemptLimiterTest {

    private static final Duration WINDOW = Duration.ofMinutes(15);

    private AttemptLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new AttemptLimiter();
    }

    private static ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials", "Неправильний email або пароль");
    }

    private void failOnce(String key, int max) {
        assertThatThrownBy(() -> limiter.guardFailures(key, max, WINDOW, () -> {
            throw unauthorized();
        })).isNotInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void allowsRequestsWithinLimit() {
        assertThatCode(() -> {
            for (int i = 0; i < 3; i++) {
                limiter.hit("auth:1.2.3.4", 3, WINDOW);
            }
        }).doesNotThrowAnyException();
    }

    @Test
    void rejectsRequestAboveLimit() {
        for (int i = 0; i < 3; i++) {
            limiter.hit("auth:1.2.3.4", 3, WINDOW);
        }
        assertThatThrownBy(() -> limiter.hit("auth:1.2.3.4", 3, WINDOW))
                .isInstanceOf(TooManyRequestsException.class)
                .satisfies(e -> assertThat(((TooManyRequestsException) e).getRetryAfterSeconds()).isPositive());
    }

    @Test
    void countsKeysIndependently() {
        for (int i = 0; i < 3; i++) {
            limiter.hit("auth:1.1.1.1", 3, WINDOW);
        }
        assertThatCode(() -> limiter.hit("auth:2.2.2.2", 3, WINDOW)).doesNotThrowAnyException();
    }

    @Test
    void blocksAfterMaximumNumberOfFailures() {
        for (int i = 0; i < 5; i++) {
            failOnce("login:user", 5);
        }
        assertThatThrownBy(() -> limiter.guardFailures("login:user", 5, WINDOW, () -> "ok"))
                .isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void successfulAttemptResetsFailureCounter() {
        for (int i = 0; i < 4; i++) {
            failOnce("login:user", 5);
        }
        assertThat(limiter.guardFailures("login:user", 5, WINDOW, () -> "ok")).isEqualTo("ok");
        for (int i = 0; i < 4; i++) {
            failOnce("login:user", 5);
        }
        assertThat(limiter.guardFailures("login:user", 5, WINDOW, () -> "ok")).isEqualTo("ok");
    }

    @Test
    void errorsOtherThanUnauthorizedAreNotCountedAsFailures() {
        for (int i = 0; i < 10; i++) {
            assertThatThrownBy(() -> limiter.guardFailures("login:user", 5, WINDOW, () -> {
                throw new ApiException(HttpStatus.BAD_REQUEST, "validation_failed", "Помилка валідації");
            })).isNotInstanceOf(TooManyRequestsException.class);
        }
        assertThat(limiter.guardFailures("login:user", 5, WINDOW, () -> "ok")).isEqualTo("ok");
    }

    @Test
    void formatsWaitTimeInSecondsAndMinutes() {
        assertThat(TooManyRequestsException.formatWait(30)).isEqualTo("30 с");
        assertThat(TooManyRequestsException.formatWait(60)).isEqualTo("60 с");
        assertThat(TooManyRequestsException.formatWait(61)).isEqualTo("2 хв");
        assertThat(TooManyRequestsException.formatWait(900)).isEqualTo("15 хв");
    }
}
