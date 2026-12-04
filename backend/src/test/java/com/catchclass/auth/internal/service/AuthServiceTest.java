package com.catchclass.auth.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.catchclass.auth.PasswordResetRequested;
import com.catchclass.auth.internal.config.AuthProperties;
import com.catchclass.auth.internal.dto.TokenPair;
import com.catchclass.auth.internal.entity.ActionToken;
import com.catchclass.auth.internal.entity.Credential;
import com.catchclass.auth.internal.entity.RefreshToken;
import com.catchclass.auth.internal.repository.ActionTokenRepository;
import com.catchclass.auth.internal.repository.CredentialRepository;
import com.catchclass.auth.internal.repository.RefreshTokenRepository;
import com.catchclass.auth.internal.security.JwtService;
import com.catchclass.auth.internal.security.TokenHasher;
import com.catchclass.shared.web.ApiException;
import com.catchclass.user.UserApi;
import com.catchclass.user.UserSummary;

/** Модульні тести автентифікації: реєстрація, вхід, ротація refresh-токенів, відновлення пароля. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {

    private static final String EMAIL = "anna@example.com";
    private static final String PASSWORD = "Passw0rd!";
    private static final String HASH = "$2a$hash";

    @Mock
    private UserApi userApi;
    @Mock
    private CredentialRepository credentials;
    @Mock
    private RefreshTokenRepository refreshTokens;
    @Mock
    private ActionTokenRepository actionTokens;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private ApplicationEventPublisher events;

    private AuthService service;
    private UserSummary user;

    @BeforeEach
    void setUp() {
        AuthProperties properties = new AuthProperties("test-only-jwt-secret-for-automated-tests-0123456789",
                Duration.ofMinutes(15), Duration.ofDays(30), Duration.ofHours(1));
        service = new AuthService(userApi, credentials, refreshTokens, actionTokens, passwordEncoder,
                new JwtService(properties), properties, events);
        user = new UserSummary(UUID.randomUUID(), EMAIL, "Анна");
        when(userApi.findById(user.id())).thenReturn(Optional.of(user));
        when(passwordEncoder.encode(PASSWORD)).thenReturn(HASH);
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
    }

    private void userIsRegistered() {
        when(userApi.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(credentials.findById(user.id())).thenReturn(Optional.of(new Credential(user.id(), HASH)));
    }

    private void refreshTokenStored(String raw, Instant expiresAt, int deleted) {
        String hash = TokenHasher.hash(raw);
        when(refreshTokens.findById(hash)).thenReturn(Optional.of(new RefreshToken(hash, user.id(), expiresAt)));
        when(refreshTokens.deleteByTokenHashIfExists(hash)).thenReturn(deleted);
    }

    private static void assertApiError(Throwable error, HttpStatus status, String code) {
        assertThat(error).isInstanceOf(ApiException.class);
        ApiException api = (ApiException) error;
        assertThat(api.getStatus()).isEqualTo(status);
        assertThat(api.getCode()).isEqualTo(code);
    }

    @Test
    void registrationStoresOnlyPasswordHash() {
        when(userApi.create(EMAIL, "Анна")).thenReturn(user);

        service.register(EMAIL, "Анна", PASSWORD);

        ArgumentCaptor<Credential> saved = ArgumentCaptor.forClass(Credential.class);
        verify(credentials).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isEqualTo(HASH).isNotEqualTo(PASSWORD);
    }

    @Test
    void registrationIssuesTokenPair() {
        when(userApi.create(EMAIL, "Анна")).thenReturn(user);

        TokenPair tokens = service.register(EMAIL, "Анна", PASSWORD);

        assertThat(tokens.accessToken()).isNotBlank();
        assertThat(tokens.refreshToken()).isNotBlank();
        assertThat(tokens.accessTokenTtlSeconds()).isEqualTo(15 * 60);
        assertThat(tokens.refreshTokenTtlSeconds()).isEqualTo(30L * 24 * 3600);
    }

    @Test
    void refreshTokenIsStoredAsHash() {
        when(userApi.create(EMAIL, "Анна")).thenReturn(user);

        TokenPair tokens = service.register(EMAIL, "Анна", PASSWORD);

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokens).save(saved.capture());
        assertThat(saved.getValue().getTokenHash())
                .isEqualTo(TokenHasher.hash(tokens.refreshToken()))
                .isNotEqualTo(tokens.refreshToken());
    }

    @Test
    void concurrentDuplicateRegistrationIsReportedAsConflict() {
        when(userApi.create(EMAIL, "Анна")).thenReturn(user);
        when(credentials.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.register(EMAIL, "Анна", PASSWORD))
                .satisfies(e -> assertApiError(e, HttpStatus.CONFLICT, "user_already_exists"));
    }

    @Test
    void loginWithCorrectPasswordSucceeds() {
        userIsRegistered();

        assertThat(service.login(EMAIL, PASSWORD).accessToken()).isNotBlank();
    }

    @Test
    void loginWithWrongPasswordIsRejectedWithoutTokens() {
        userIsRegistered();

        assertThatThrownBy(() -> service.login(EMAIL, "Wrong-pass1!"))
                .satisfies(e -> assertApiError(e, HttpStatus.UNAUTHORIZED, "invalid_credentials"));
        verify(refreshTokens, never()).save(any());
    }

    @Test
    void unknownEmailGetsSameErrorAsWrongPassword() {
        when(userApi.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login("nobody@example.com", PASSWORD))
                .satisfies(e -> assertApiError(e, HttpStatus.UNAUTHORIZED, "invalid_credentials"));
    }

    @Test
    void refreshRotatesToken() {
        refreshTokenStored("old-token", Instant.now().plusSeconds(3600), 1);

        TokenPair tokens = service.refresh("old-token");

        assertThat(tokens.refreshToken()).isNotEqualTo("old-token");
        verify(refreshTokens).deleteByTokenHashIfExists(TokenHasher.hash("old-token"));
    }

    @Test
    void unknownRefreshTokenIsRejected() {
        when(refreshTokens.findById(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refresh("forged-token"))
                .satisfies(e -> assertApiError(e, HttpStatus.UNAUTHORIZED, "invalid_refresh_token"));
    }

    @Test
    void expiredRefreshTokenIsRejectedAndRemoved() {
        refreshTokenStored("expired-token", Instant.now().minusSeconds(60), 1);

        assertThatThrownBy(() -> service.refresh("expired-token"))
                .satisfies(e -> assertApiError(e, HttpStatus.UNAUTHORIZED, "invalid_refresh_token"));
        verify(refreshTokens).deleteByTokenHashIfExists(TokenHasher.hash("expired-token"));
        verify(refreshTokens, never()).save(any());
    }

    @Test
    void refreshTokenUsedTwiceAtOnceIsRejectedSecondTime() {
        refreshTokenStored("raced-token", Instant.now().plusSeconds(3600), 0);

        assertThatThrownBy(() -> service.refresh("raced-token"))
                .satisfies(e -> assertApiError(e, HttpStatus.UNAUTHORIZED, "invalid_refresh_token"));
    }

    @Test
    void passwordResetForUnknownEmailDoesNothingVisible() {
        when(userApi.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        service.forgotPassword("nobody@example.com");

        verify(actionTokens, never()).save(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void passwordResetStoresTokenAndRequestsEmail() {
        userIsRegistered();

        service.forgotPassword(EMAIL);

        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(event.capture());
        PasswordResetRequested requested = (PasswordResetRequested) event.getValue();
        assertThat(requested.email()).isEqualTo(EMAIL);
        verify(actionTokens).save(any(ActionToken.class));
        assertThat(requested.resetToken()).isNotBlank();
    }

    @Test
    void validResetTokenChangesPassword() {
        String hash = TokenHasher.hash("reset-token");
        Credential credential = new Credential(user.id(), HASH);
        when(actionTokens.findById(hash)).thenReturn(Optional.of(
                new ActionToken(hash, user.id(), ActionToken.Type.PASSWORD_RESET, Instant.now().plusSeconds(600))));
        when(actionTokens.deleteByTokenHashIfExists(hash)).thenReturn(1);
        when(credentials.findById(user.id())).thenReturn(Optional.of(credential));
        when(passwordEncoder.encode("N3w-password!")).thenReturn("$2a$new");

        service.resetPassword("reset-token", "N3w-password!");

        assertThat(credential.getPasswordHash()).isEqualTo("$2a$new");
    }

    @Test
    void expiredResetTokenIsRejected() {
        String hash = TokenHasher.hash("old-reset-token");
        when(actionTokens.findById(hash)).thenReturn(Optional.of(
                new ActionToken(hash, user.id(), ActionToken.Type.PASSWORD_RESET, Instant.now().minusSeconds(1))));

        assertThatThrownBy(() -> service.resetPassword("old-reset-token", "N3w-password!"))
                .satisfies(e -> assertApiError(e, HttpStatus.BAD_REQUEST, "invalid_token"));
        verify(credentials, never()).findById(any());
    }
}
