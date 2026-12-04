package com.catchclass.user.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import com.catchclass.shared.web.ApiException;
import com.catchclass.user.UserSummary;
import com.catchclass.user.internal.dto.UserProfileResponse;
import com.catchclass.user.internal.entity.Photo;
import com.catchclass.user.internal.entity.User;
import com.catchclass.user.internal.repository.BannerRepository;
import com.catchclass.user.internal.repository.PhotoRepository;
import com.catchclass.user.internal.repository.UserRepository;

/** Модульні тести профілю користувача: створення, оновлення імені, завантаження фото. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserServiceTest {

    private static final byte[] IMAGE = {1, 2, 3};

    @Mock
    private UserRepository repository;
    @Mock
    private PhotoRepository photoRepository;
    @Mock
    private BannerRepository bannerRepository;

    @InjectMocks
    private UserService service;

    private User existingUser() {
        User user = new User(UUID.randomUUID(), "anna@example.com", "Анна");
        when(repository.findById(user.getId())).thenReturn(Optional.of(user));
        return user;
    }

    private static void assertApiError(Throwable error, HttpStatus status, String code) {
        assertThat(error).isInstanceOf(ApiException.class);
        ApiException api = (ApiException) error;
        assertThat(api.getStatus()).isEqualTo(status);
        assertThat(api.getCode()).isEqualTo(code);
    }

    @Test
    void newUserIsCreatedWithGivenData() {
        UserSummary summary = service.create("anna@example.com", "Анна");

        assertThat(summary.email()).isEqualTo("anna@example.com");
        assertThat(summary.displayName()).isEqualTo("Анна");
        assertThat(summary.id()).isNotNull();
        verify(repository).saveAndFlush(any(User.class));
    }

    @Test
    void existingEmailIsRejected() {
        when(repository.findByEmail("anna@example.com"))
                .thenReturn(Optional.of(new User(UUID.randomUUID(), "anna@example.com", "Анна")));

        assertThatThrownBy(() -> service.create("anna@example.com", "Інша Анна"))
                .satisfies(e -> assertApiError(e, HttpStatus.CONFLICT, "user_already_exists"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void missingUserProfileIsReportedAsNotFound() {
        UUID missing = UUID.randomUUID();
        when(repository.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProfile(missing))
                .satisfies(e -> assertApiError(e, HttpStatus.NOT_FOUND, "user_not_found"));
    }

    @Test
    void displayNameIsUpdated() {
        User user = existingUser();

        UserProfileResponse profile = service.updateProfile(user.getId(), "Анна Петренко");

        assertThat(profile.displayName()).isEqualTo("Анна Петренко");
        assertThat(user.getDisplayName()).isEqualTo("Анна Петренко");
    }

    @Test
    void profileWithoutImagesHasNoImageLinks() {
        User user = existingUser();

        UserProfileResponse profile = service.getProfile(user.getId());

        assertThat(profile.photoUrl()).isNull();
        assertThat(profile.bannerUrl()).isNull();
    }

    @Test
    void imageLinksPointToApiAndBannerLinkChangesWithUpdate() {
        User user = existingUser();
        Instant updatedAt = Instant.parse("2026-11-01T12:00:00Z");
        when(photoRepository.existsById(user.getId())).thenReturn(true);
        when(bannerRepository.findUpdatedAt(user.getId())).thenReturn(Optional.of(updatedAt));

        UserProfileResponse profile = service.getProfile(user.getId());

        assertThat(profile.photoUrl()).isEqualTo("/api/users/" + user.getId() + "/photo");
        assertThat(profile.bannerUrl()).isEqualTo("/api/users/" + user.getId() + "/banner?v=" + updatedAt.toEpochMilli());
    }

    @Test
    void firstPhotoIsSaved() {
        User user = existingUser();

        service.updatePhoto(user.getId(), new MockMultipartFile("file", "a.png", "image/png", IMAGE));

        verify(photoRepository).save(any(Photo.class));
    }

    @Test
    void existingPhotoIsReplaced() {
        User user = existingUser();
        Photo photo = mock(Photo.class);
        when(photoRepository.findById(user.getId())).thenReturn(Optional.of(photo));

        service.updatePhoto(user.getId(), new MockMultipartFile("file", "a.webp", "image/webp", IMAGE));

        verify(photo).replace("image/webp", IMAGE);
        verify(photoRepository, never()).save(any());
    }

    @Test
    void unsupportedImageTypeIsRejected() {
        User user = existingUser();

        assertThatThrownBy(() -> service.updatePhoto(user.getId(),
                new MockMultipartFile("file", "a.gif", "image/gif", IMAGE)))
                .satisfies(e -> assertApiError(e, HttpStatus.BAD_REQUEST, "unsupported_file_type"));
    }

    @Test
    void emptyFileIsRejected() {
        User user = existingUser();

        assertThatThrownBy(() -> service.updateBanner(user.getId(),
                new MockMultipartFile("file", "a.png", "image/png", new byte[0])))
                .satisfies(e -> assertApiError(e, HttpStatus.BAD_REQUEST, "empty_file"));
        verify(bannerRepository, never()).save(any());
    }

    @Test
    void missingPhotoIsReportedAsNotFound() {
        UUID id = UUID.randomUUID();
        when(photoRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getPhoto(id))
                .satisfies(e -> assertApiError(e, HttpStatus.NOT_FOUND, "photo_not_found"));
    }
}
