package com.catchclass.auth.internal.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/** Модульні тести валідації даних реєстрації (правила пароля, пошти та імені). */
class RegisterRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static Set<ConstraintViolation<RegisterRequest>> validate(String email, String name, String password) {
        return validator.validate(new RegisterRequest(email, name, password));
    }

    private static boolean hasViolationOn(Set<ConstraintViolation<RegisterRequest>> violations, String field) {
        return violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals(field));
    }

    @Test
    void acceptsValidRegistrationData() {
        assertThat(validate("anna@example.com", "Анна", "Passw0rd!")).isEmpty();
    }

    @Test
    void acceptsPasswordOfMinimumLength() {
        assertThat(validate("anna@example.com", "Анна", "Passw0r!")).isEmpty(); // рівно 8 символів
    }

    @Test
    void acceptsPasswordOfMaximumLength() {
        String password = "A1!" + "a".repeat(69); // рівно 72 символи — межа BCrypt
        assertThat(validate("anna@example.com", "Анна", password)).isEmpty();
    }

    @Test
    void rejectsPasswordShorterThanEightCharacters() {
        assertThat(hasViolationOn(validate("anna@example.com", "Анна", "Pa1!"), "password")).isTrue();
    }

    @Test
    void rejectsPasswordLongerThanSeventyTwoCharacters() {
        String password = "A1!" + "a".repeat(70); // 73 символи
        assertThat(hasViolationOn(validate("anna@example.com", "Анна", password), "password")).isTrue();
    }

    @Test
    void rejectsPasswordWithoutDigit() {
        assertThat(hasViolationOn(validate("anna@example.com", "Анна", "Password!"), "password")).isTrue();
    }

    @Test
    void rejectsPasswordWithoutSpecialCharacter() {
        assertThat(hasViolationOn(validate("anna@example.com", "Анна", "Passw0rdd"), "password")).isTrue();
    }

    @Test
    void rejectsBlankPassword() {
        assertThat(hasViolationOn(validate("anna@example.com", "Анна", ""), "password")).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-an-email", "anna@", "@example.com", ""})
    void rejectsInvalidEmail(String email) {
        assertThat(hasViolationOn(validate(email, "Анна", "Passw0rd!"), "email")).isTrue();
    }

    @Test
    void rejectsBlankDisplayName() {
        assertThat(hasViolationOn(validate("anna@example.com", " ", "Passw0rd!"), "displayName")).isTrue();
    }

    @Test
    void rejectsTooLongDisplayName() {
        assertThat(hasViolationOn(validate("anna@example.com", "а".repeat(101), "Passw0rd!"), "displayName")).isTrue();
    }
}
