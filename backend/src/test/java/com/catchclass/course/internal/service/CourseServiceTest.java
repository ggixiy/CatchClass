package com.catchclass.course.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import com.catchclass.course.CourseDeleted;
import com.catchclass.course.internal.dto.CourseMemberResponse;
import com.catchclass.course.internal.dto.CourseRequest;
import com.catchclass.course.internal.dto.CourseResponse;
import com.catchclass.course.internal.entity.Course;
import com.catchclass.course.internal.entity.CourseMember;
import com.catchclass.course.internal.repository.CourseMemberRepository;
import com.catchclass.course.internal.repository.CourseRepository;
import com.catchclass.shared.web.ApiException;
import com.catchclass.user.UserApi;
import com.catchclass.user.UserSummary;

/** Модульні тести бізнес-логіки курсів: права доступу, коди запрошення, керування учасниками. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CourseServiceTest {

    private static final UUID TEACHER = UUID.randomUUID();
    private static final UUID STUDENT = UUID.randomUUID();
    private static final UUID STRANGER = UUID.randomUUID();

    @Mock
    private CourseRepository courses;
    @Mock
    private CourseMemberRepository members;
    @Mock
    private UserApi userApi;
    @Mock
    private ApplicationEventPublisher events;

    @InjectMocks
    private CourseService service;

    private Course existingCourse() {
        Course course = new Course(UUID.randomUUID(), "Програмна інженерія", null, TEACHER, "ABCD2345");
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));
        when(userApi.findById(TEACHER)).thenReturn(Optional.of(new UserSummary(TEACHER, "t@example.com", "Викладач")));
        return course;
    }

    private static void assertApiError(Throwable error, HttpStatus status, String code) {
        assertThat(error).isInstanceOf(ApiException.class);
        ApiException api = (ApiException) error;
        assertThat(api.getStatus()).isEqualTo(status);
        assertThat(api.getCode()).isEqualTo(code);
    }

    @Test
    void createdCourseHasTrimmedTitleAndReadableInviteCode() {
        CourseResponse response = service.create(TEACHER, new CourseRequest("  Бази даних  ", "   "));

        assertThat(response.title()).isEqualTo("Бази даних");
        assertThat(response.description()).isNull();
        assertThat(response.owner()).isTrue();
        assertThat(response.inviteCode()).matches("[A-HJ-NP-Z2-9]{8}");
        verify(courses).save(any(Course.class));
    }

    @Test
    void inviteCodeIsRegeneratedWhenGeneratedCodeIsTaken() {
        Course taken = new Course(UUID.randomUUID(), "Інший курс", null, STRANGER, "TAKEN234");
        when(courses.findByInviteCode(anyString())).thenReturn(Optional.of(taken), Optional.empty());

        service.create(TEACHER, new CourseRequest("Бази даних", null));

        verify(courses, times(2)).findByInviteCode(anyString());
    }

    @Test
    void studentJoinsByCodeRegardlessOfCaseAndSpaces() {
        Course course = existingCourse();
        when(courses.findByInviteCode("ABCD2345")).thenReturn(Optional.of(course));

        CourseResponse response = service.join(STUDENT, "  abcd2345 ");

        ArgumentCaptor<CourseMember> saved = ArgumentCaptor.forClass(CourseMember.class);
        verify(members).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(STUDENT);
        assertThat(response.owner()).isFalse();
        assertThat(response.inviteCode()).isNull();
    }

    @Test
    void unknownInviteCodeIsRejected() {
        when(courses.findByInviteCode("ZZZZZZZZ")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.join(STUDENT, "ZZZZZZZZ"))
                .satisfies(e -> assertApiError(e, HttpStatus.NOT_FOUND, "invalid_invite_code"));
    }

    @Test
    void repeatedJoinDoesNotDuplicateMembership() {
        Course course = existingCourse();
        when(courses.findByInviteCode("ABCD2345")).thenReturn(Optional.of(course));
        when(members.existsByCourseIdAndUserId(course.getId(), STUDENT)).thenReturn(true);

        service.join(STUDENT, "ABCD2345");

        verify(members, never()).save(any());
    }

    @Test
    void ownerJoiningOwnCourseIsNotAddedAsMember() {
        Course course = existingCourse();
        when(courses.findByInviteCode("ABCD2345")).thenReturn(Optional.of(course));

        CourseResponse response = service.join(TEACHER, "ABCD2345");

        verify(members, never()).save(any());
        assertThat(response.owner()).isTrue();
        assertThat(response.inviteCode()).isEqualTo("ABCD2345");
    }

    @Test
    void onlyOwnerCanEditCourse() {
        Course course = existingCourse();

        assertThatThrownBy(() -> service.update(course.getId(), STUDENT, new CourseRequest("Нова назва", null)))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_course_owner"));
        assertThat(course.getTitle()).isEqualTo("Програмна інженерія");
    }

    @Test
    void regeneratedInviteCodeDiffersFromPrevious() {
        Course course = existingCourse();

        CourseResponse response = service.regenerateCode(course.getId(), TEACHER);

        assertThat(response.inviteCode()).isNotEqualTo("ABCD2345").matches("[A-HJ-NP-Z2-9]{8}");
    }

    @Test
    void deletingCoursePublishesEventForMeetingModule() {
        Course course = existingCourse();

        service.delete(course.getId(), TEACHER);

        verify(courses).delete(course);
        verify(events).publishEvent(new CourseDeleted(course.getId()));
    }

    @Test
    void strangerCannotDeleteCourse() {
        Course course = existingCourse();

        assertThatThrownBy(() -> service.delete(course.getId(), STRANGER))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_course_owner"));
        verify(courses, never()).delete(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void outsiderCannotViewCourse() {
        Course course = existingCourse();

        assertThatThrownBy(() -> service.get(course.getId(), STRANGER))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_course_member"));
    }

    @Test
    void missingCourseIsReportedAsNotFound() {
        UUID missing = UUID.randomUUID();
        when(courses.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(missing, TEACHER))
                .satisfies(e -> assertApiError(e, HttpStatus.NOT_FOUND, "course_not_found"));
    }

    @Test
    void memberListStartsWithOwner() {
        Course course = existingCourse();
        when(members.findByCourseId(course.getId())).thenReturn(List.of(new CourseMember(course.getId(), STUDENT)));
        when(members.existsByCourseIdAndUserId(course.getId(), STUDENT)).thenReturn(true);

        List<CourseMemberResponse> list = service.listMembers(course.getId(), STUDENT);

        assertThat(list).extracting(CourseMemberResponse::userId).containsExactly(TEACHER, STUDENT);
        assertThat(list.get(0).owner()).isTrue();
        assertThat(list.get(1).owner()).isFalse();
    }

    @Test
    void studentCanLeaveCourse() {
        Course course = existingCourse();

        service.removeMember(course.getId(), STUDENT, STUDENT);

        verify(members).deleteByCourseIdAndUserId(course.getId(), STUDENT);
    }

    @Test
    void studentCannotRemoveOtherMembers() {
        Course course = existingCourse();

        assertThatThrownBy(() -> service.removeMember(course.getId(), STUDENT, STRANGER))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_course_owner"));
        verify(members, never()).deleteByCourseIdAndUserId(any(), any());
    }

    @Test
    void ownerCannotLeaveOwnCourse() {
        Course course = existingCourse();

        assertThatThrownBy(() -> service.removeMember(course.getId(), TEACHER, TEACHER))
                .satisfies(e -> assertApiError(e, HttpStatus.BAD_REQUEST, "owner_cannot_leave"));
    }

    @Test
    void courseIdsForUserCombineOwnedAndJoinedWithoutDuplicates() {
        Course owned = new Course(UUID.randomUUID(), "Свій курс", null, STUDENT, "OWNED234");
        UUID joinedId = UUID.randomUUID();
        when(courses.findByOwnerUserId(STUDENT)).thenReturn(List.of(owned));
        when(members.findByUserId(STUDENT)).thenReturn(List.of(
                new CourseMember(joinedId, STUDENT), new CourseMember(owned.getId(), STUDENT)));

        assertThat(service.findCourseIdsForUser(STUDENT)).containsExactly(owned.getId(), joinedId);
    }
}
