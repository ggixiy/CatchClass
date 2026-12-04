package com.catchclass.room.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

import com.catchclass.meeting.MeetingAccess;
import com.catchclass.meeting.MeetingApi;
import com.catchclass.room.internal.config.LiveKitProperties;
import com.catchclass.room.internal.dto.RoomStatusResponse;
import com.catchclass.room.internal.livekit.LiveKitAdminClient;
import com.catchclass.room.internal.repository.AttendanceSessionRepository;
import com.catchclass.room.internal.waiting.ScreenShareRequestRegistry;
import com.catchclass.room.internal.waiting.WaitingRoomRegistry;
import com.catchclass.shared.web.ApiException;
import com.catchclass.user.UserApi;
import com.catchclass.user.UserSummary;

/** Модульні тести керування кімнатою заняття: допуск учасників, виключення, завершення заняття. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RoomServiceTest {

    private static final String PUBLIC_ID = "123456789";
    private static final UUID HOST = UUID.randomUUID();
    private static final UUID GUEST = UUID.randomUUID();

    @Mock
    private MeetingApi meetingApi;
    @Mock
    private UserApi userApi;
    @Mock
    private LiveKitAdminClient adminClient;
    @Mock
    private AttendanceSessionRepository attendance;

    private RoomService service;
    private UUID meetingId;

    @BeforeEach
    void setUp() {
        LiveKitProperties properties = new LiveKitProperties("wss://test.livekit.invalid", "test-api-key",
                "test-only-livekit-secret-0123456789abcdef");
        service = new RoomService(meetingApi, userApi, new WaitingRoomRegistry(), new ScreenShareRequestRegistry(),
                properties, adminClient, attendance);
        meetingId = UUID.randomUUID();
        when(userApi.findById(HOST)).thenReturn(Optional.of(new UserSummary(HOST, "host@example.com", "Викладач")));
        when(userApi.findById(GUEST)).thenReturn(Optional.of(new UserSummary(GUEST, "guest@example.com", "Студент")));
    }

    private void meetingWithWaitingRoom(boolean waitingRoom) {
        MeetingAccess meeting = new MeetingAccess(meetingId, PUBLIC_ID, "Лекція", HOST, waitingRoom, null);
        when(meetingApi.checkAccess(eq(PUBLIC_ID), any(), any())).thenReturn(Optional.of(meeting));
        when(meetingApi.findById(meetingId)).thenReturn(Optional.of(meeting));
    }

    private RoomStatusResponse join(UUID userId) {
        return service.join(userId, PUBLIC_ID, null);
    }

    private static void assertApiError(Throwable error, HttpStatus status, String code) {
        assertThat(error).isInstanceOf(ApiException.class);
        ApiException api = (ApiException) error;
        assertThat(api.getStatus()).isEqualTo(status);
        assertThat(api.getCode()).isEqualTo(code);
    }

    @Test
    void hostIsAdmittedImmediatelyWithLiveKitToken() {
        meetingWithWaitingRoom(true);

        RoomStatusResponse status = join(HOST);

        assertThat(status.status()).isEqualTo("ADMITTED");
        assertThat(status.isHost()).isTrue();
        assertThat(status.accessToken()).isNotBlank();
        assertThat(status.serverUrl()).isEqualTo("wss://test.livekit.invalid");
    }

    @Test
    void guestWaitsUntilHostArrives() {
        meetingWithWaitingRoom(false);

        RoomStatusResponse status = join(GUEST);

        assertThat(status.status()).isEqualTo("WAITING_FOR_HOST");
        assertThat(status.accessToken()).isNull();
        assertThat(status.serverUrl()).isNull();
    }

    @Test
    void waitingGuestIsAdmittedWhenHostArrivesAndWaitingRoomIsOff() {
        meetingWithWaitingRoom(false);
        join(GUEST);

        join(HOST);

        assertThat(service.getStatus(meetingId, GUEST).status()).isEqualTo("ADMITTED");
    }

    @Test
    void guestQueuesForApprovalWhenWaitingRoomIsOn() {
        meetingWithWaitingRoom(true);
        join(HOST);

        RoomStatusResponse status = join(GUEST);

        assertThat(status.status()).isEqualTo("WAITING");
        assertThat(service.listWaiting(meetingId, HOST)).hasSize(1);
    }

    @Test
    void wrongMeetingPasswordIsRejected() {
        when(meetingApi.checkAccess(anyString(), any(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.join(GUEST, PUBLIC_ID, "WRONG1"))
                .satisfies(e -> assertApiError(e, HttpStatus.UNAUTHORIZED, "invalid_meeting_credentials"));
    }

    @Test
    void admittedGuestReceivesToken() {
        meetingWithWaitingRoom(true);
        join(HOST);
        join(GUEST);

        service.admit(meetingId, HOST, GUEST);

        RoomStatusResponse status = service.getStatus(meetingId, GUEST);
        assertThat(status.status()).isEqualTo("ADMITTED");
        assertThat(status.accessToken()).isNotBlank();
        assertThat(status.isHost()).isFalse();
    }

    @Test
    void onlyHostCanAdmitGuests() {
        meetingWithWaitingRoom(true);
        join(HOST);
        join(GUEST);

        assertThatThrownBy(() -> service.admit(meetingId, GUEST, GUEST))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_meeting_host"));
    }

    @Test
    void deniedGuestCanRequestAgain() {
        meetingWithWaitingRoom(true);
        join(HOST);
        join(GUEST);
        service.deny(meetingId, HOST, GUEST);
        assertThat(service.getStatus(meetingId, GUEST).status()).isEqualTo("DENIED");

        assertThat(join(GUEST).status()).isEqualTo("WAITING");
    }

    @Test
    void kickedGuestNeedsApprovalEvenWithoutWaitingRoom() {
        meetingWithWaitingRoom(false);
        join(HOST);
        join(GUEST);

        service.kick(meetingId, HOST, GUEST);

        verify(adminClient).removeParticipant(PUBLIC_ID, GUEST.toString());
        assertThat(join(GUEST).status()).isEqualTo("WAITING");
    }

    @Test
    void muteAllKeepsHostMicrophone() {
        meetingWithWaitingRoom(false);

        service.muteAll(meetingId, HOST);

        verify(adminClient).muteAllAudio(PUBLIC_ID, HOST.toString());
    }

    @Test
    void muteAllStatusFollowsHostToggle() {
        meetingWithWaitingRoom(false);
        assertThat(service.muteAllStatus(meetingId, HOST).active()).isFalse();

        service.muteAll(meetingId, HOST);
        assertThat(service.muteAllStatus(meetingId, HOST).active()).isTrue();

        service.unmuteAll(meetingId, HOST);
        assertThat(service.muteAllStatus(meetingId, HOST).active()).isFalse();
        verify(adminClient).unmuteAllAudio(PUBLIC_ID, HOST.toString());
    }

    @Test
    void muteAllStatusIsHiddenFromGuests() {
        meetingWithWaitingRoom(false);

        assertThatThrownBy(() -> service.muteAllStatus(meetingId, GUEST))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_meeting_host"));
    }

    @Test
    void endedMeetingIsReportedToWaitingGuests() {
        meetingWithWaitingRoom(true);
        join(HOST);
        join(GUEST);

        service.endForAll(meetingId, HOST);

        verify(adminClient).deleteRoom(PUBLIC_ID);
        assertThat(service.getStatus(meetingId, GUEST).status()).isEqualTo("ENDED");
    }

    @Test
    void guestCannotEndMeeting() {
        meetingWithWaitingRoom(false);

        assertThatThrownBy(() -> service.endForAll(meetingId, GUEST))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_meeting_host"));
        verify(adminClient, never()).deleteRoom(anyString());
    }

    @Test
    void screenShareIsGrantedOnlyAfterHostApproval() {
        meetingWithWaitingRoom(false);
        join(HOST);
        join(GUEST);
        service.requestScreenShare(meetingId, GUEST);
        assertThat(service.listScreenShareRequests(meetingId, HOST)).hasSize(1);

        service.approveScreenShare(meetingId, HOST, GUEST);

        verify(adminClient).allowScreenShare(PUBLIC_ID, GUEST.toString());
        assertThat(service.listScreenShareRequests(meetingId, HOST)).isEmpty();
    }

    @Test
    void inviteIsAvailableOnlyToAdmittedParticipants() {
        meetingWithWaitingRoom(true);
        join(HOST);
        join(GUEST);

        assertThatThrownBy(() -> service.getInvite(meetingId, GUEST))
                .satisfies(e -> assertApiError(e, HttpStatus.FORBIDDEN, "not_in_room"));
        assertThat(service.getInvite(meetingId, HOST).publicId()).isEqualTo(PUBLIC_ID);
    }
}
