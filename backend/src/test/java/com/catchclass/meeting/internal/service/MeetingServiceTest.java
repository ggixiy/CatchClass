package com.catchclass.meeting.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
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

import com.catchclass.course.CourseApi;
import com.catchclass.meeting.internal.dto.CreateMeetingRequest;
import com.catchclass.meeting.internal.dto.MeetingOccurrenceResponse;
import com.catchclass.meeting.internal.dto.MeetingResponse;
import com.catchclass.meeting.internal.dto.UpdateMeetingRequest;
import com.catchclass.meeting.internal.entity.Meeting;
import com.catchclass.meeting.internal.entity.RecurrenceRule;
import com.catchclass.meeting.internal.repository.MeetingRepository;
import com.catchclass.shared.web.ApiException;

/** Модульні тести планування занять: паролі, перевірка накладок у розкладі, права організатора. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MeetingServiceTest {

    private static final UUID HOST = UUID.randomUUID();
    private static final UUID STUDENT = UUID.randomUUID();
    private static final Instant MONDAY_10 = Instant.parse("2030-03-04T10:00:00Z");

    @Mock
    private MeetingRepository repository;
    @Mock
    private CourseApi courseApi;

    @InjectMocks
    private MeetingService service;

    private static CreateMeetingRequest request(Instant start, int minutes, RecurrenceRule rule,
                                                boolean requirePassword, String password, UUID courseId) {
        return new CreateMeetingRequest("Лекція", null, start, minutes, rule, null, requirePassword, password,
                true, courseId);
    }

    private static CreateMeetingRequest single(Instant start, int minutes) {
        return request(start, minutes, RecurrenceRule.NONE, false, null, null);
    }

    private static Meeting meeting(UUID host, Instant start, int minutes, RecurrenceRule rule, boolean instant) {
        return new Meeting(UUID.randomUUID(), "123456789", null, host, "Наявне заняття", null, start, minutes,
                rule, null, false, instant);
    }

    private void hostAlreadyHas(Meeting... meetings) {
        when(repository.findByHostUserId(HOST)).thenReturn(List.of(meetings));
    }

    private Meeting stored(Meeting meeting) {
        when(repository.findById(meeting.getId())).thenReturn(Optional.of(meeting));
        return meeting;
    }

    private static void assertApiError(Throwable error, HttpStatus status, String code) {
        assertThat(error).isInstanceOf(ApiException.class);
        ApiException api = (ApiException) error;
        assertThat(api.getStatus()).isEqualTo(status);
        assertThat(api.getCode()).isEqualTo(code);
    }

    @Test
    void createdMeetingGetsNineDigitPublicId() {
        MeetingResponse response = service.create(HOST, single(MONDAY_10, 60));

        assertThat(response.publicId()).matches("\\d{9}");
        verify(repository).save(any(Meeting.class));
    }

    @Test
    void meetingWithoutPasswordRequirementStoresNoPassword() {
        MeetingResponse response = service.create(HOST,
                request(MONDAY_10, 60, RecurrenceRule.NONE, false, "IGNORED", null));

        assertThat(response.password()).isNull();
    }

    @Test
    void requiredPasswordIsStored() {
        MeetingResponse response = service.create(HOST,
                request(MONDAY_10, 60, RecurrenceRule.NONE, true, "ABC123", null));

        assertThat(response.password()).isEqualTo("ABC123");
    }

    @Test
    void requiredButBlankPasswordIsRejected() {
        assertThatThrownBy(() -> service.create(HOST, request(MONDAY_10, 60, RecurrenceRule.NONE, true, "  ", null)))
                .satisfies(e -> assertApiError(e, HttpStatus.BAD_REQUEST, "password_required"));
        verify(repository, never()).save(any());
    }

    @Test
    void overlappingMeetingIsRejected() {
        hostAlreadyHas(meeting(HOST, MONDAY_10, 90, RecurrenceRule.NONE, false));

        assertThatThrownBy(() -> service.create(HOST, single(MONDAY_10.plusSeconds(3600), 60)))
                .satisfies(e -> assertApiError(e, HttpStatus.CONFLICT, "schedule_conflict"));
    }

    @Test
    void meetingStartingRightAfterPreviousEndsIsAccepted() {
        hostAlreadyHas(meeting(HOST, MONDAY_10, 90, RecurrenceRule.NONE, false));

        assertThatCode(() -> service.create(HOST, single(MONDAY_10.plusSeconds(90 * 60), 60)))
                .doesNotThrowAnyException();
    }

    @Test
    void weeklySeriesConflictsWithMeetingInLaterWeek() {
        hostAlreadyHas(meeting(HOST, MONDAY_10.plusSeconds(3 * 7 * 24 * 3600), 60, RecurrenceRule.NONE, false));

        assertThatThrownBy(() -> service.create(HOST,
                request(MONDAY_10, 60, RecurrenceRule.WEEKLY, false, null, null)))
                .satisfies(e -> assertApiError(e, HttpStatus.CONFLICT, "schedule_conflict"));
    }

    @Test
    void instantMeetingsDoNotBlockSchedule() {
        hostAlreadyHas(meeting(HOST, MONDAY_10, 60, RecurrenceRule.NONE, true));

        assertThatCode(() -> service.create(HOST, single(MONDAY_10, 60))).doesNotThrowAnyException();
    }

    @Test
    void editedMeetingDoesNotConflictWithItself() {
        Meeting own = stored(meeting(HOST, MONDAY_10, 60, RecurrenceRule.NONE, false));
        hostAlreadyHas(own);
        UpdateMeetingRequest update = new UpdateMeetingRequest("Нова назва", null, MONDAY_10.plusSeconds(1800), 60,
                RecurrenceRule.NONE, null, false, null, false, null);

        MeetingResponse response = service.update(own.getId(), HOST, update);

        assertThat(response.title()).isEqualTo("Нова назва");
        assertThat(response.startTime()).isEqualTo(MONDAY_10.plusSeconds(1800));
    }

    @Test
    void meetingCanBeLinkedOnlyToOwnCourse() {
        UUID foreignCourse = UUID.randomUUID();
        when(courseApi.isOwner(foreignCourse, HOST)).thenReturn(false);

        assertThatThrownBy(() -> service.create(HOST,
                request(MONDAY_10, 60, RecurrenceRule.NONE, false, null, foreignCourse)))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_course_owner"));
    }

    @Test
    void onlyHostCanDeleteMeeting() {
        Meeting meeting = stored(meeting(HOST, MONDAY_10, 60, RecurrenceRule.NONE, false));

        assertThatThrownBy(() -> service.delete(meeting.getId(), STUDENT))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_meeting_host"));
        verify(repository, never()).delete(any());
    }

    @Test
    void deletingMissingMeetingReportsNotFound() {
        UUID missing = UUID.randomUUID();
        when(repository.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(missing, HOST))
                .satisfies(e -> assertApiError(e, HttpStatus.NOT_FOUND, "meeting_not_found"));
    }

    @Test
    void deletingOneOccurrenceOfSeriesKeepsTheRest() {
        Meeting series = stored(meeting(HOST, MONDAY_10, 60, RecurrenceRule.WEEKLY, false));
        hostAlreadyHas(series);
        Instant secondWeek = MONDAY_10.plusSeconds(7 * 24 * 3600);

        service.deleteOccurrence(series.getId(), HOST, secondWeek);

        verify(repository, never()).delete(any());
        List<MeetingOccurrenceResponse> month = service.listOccurrences(HOST, MONDAY_10, MONDAY_10.plusSeconds(27 * 24 * 3600));
        assertThat(month).extracting(MeetingOccurrenceResponse::startTime)
                .hasSize(3)
                .doesNotContain(secondWeek);
    }

    @Test
    void deletingOccurrenceOfSingleMeetingDeletesMeeting() {
        Meeting single = stored(meeting(HOST, MONDAY_10, 60, RecurrenceRule.NONE, false));

        service.deleteOccurrence(single.getId(), HOST, MONDAY_10);

        verify(repository).delete(single);
    }

    @Test
    void scheduleIncludesCourseMeetingsButHidesInstantOnes() {
        UUID courseId = UUID.randomUUID();
        Meeting ownInstant = meeting(STUDENT, MONDAY_10, 60, RecurrenceRule.NONE, true);
        Meeting courseLecture = meeting(HOST, MONDAY_10.plusSeconds(86_400), 60, RecurrenceRule.NONE, false);
        courseLecture.assignToCourse(courseId);
        when(repository.findByHostUserId(STUDENT)).thenReturn(List.of(ownInstant));
        when(courseApi.findCourseIdsForUser(STUDENT)).thenReturn(List.of(courseId));
        when(repository.findByCourseIdIn(List.of(courseId))).thenReturn(List.of(courseLecture));

        List<MeetingOccurrenceResponse> schedule =
                service.listOccurrences(STUDENT, MONDAY_10.minusSeconds(3600), MONDAY_10.plusSeconds(7 * 86_400));

        assertThat(schedule).hasSize(1);
        assertThat(schedule.get(0).meetingId()).isEqualTo(courseLecture.getId());
        assertThat(schedule.get(0).own()).isFalse();
    }

    @Test
    void courseMemberEntersProtectedMeetingWithoutPassword() {
        UUID courseId = UUID.randomUUID();
        Meeting lecture = new Meeting(UUID.randomUUID(), "987654321", "SECRET", HOST, "Лекція", null, MONDAY_10, 60,
                RecurrenceRule.NONE, null, true, false);
        lecture.assignToCourse(courseId);
        when(repository.findByPublicId("987654321")).thenReturn(Optional.of(lecture));
        when(courseApi.isMemberOrOwner(courseId, STUDENT)).thenReturn(true);

        assertThat(service.checkAccess("987654321", null, STUDENT)).isPresent();
        assertThat(service.checkAccess("987654321", "WRONG", UUID.randomUUID())).isEmpty();
    }

    @Test
    void courseScheduleIsHiddenFromOutsiders() {
        UUID courseId = UUID.randomUUID();
        when(courseApi.isMemberOrOwner(courseId, STUDENT)).thenReturn(false);

        assertThatThrownBy(() -> service.listCourseOccurrences(STUDENT, courseId, MONDAY_10, MONDAY_10.plusSeconds(3600)))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_course_member"));
    }
}
