package com.catchclass.room.internal.waiting;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Модульні тести реєстру кімнати очікування. */
class WaitingRoomRegistryTest {

    private final UUID meetingId = UUID.randomUUID();
    private WaitingRoomRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new WaitingRoomRegistry();
    }

    @Test
    void guestWithoutAutoAdmitWaits() {
        WaitingGuest guest = registry.putIfAbsent(meetingId, UUID.randomUUID(), "Олег", false, false);

        assertThat(guest.getStatus()).isEqualTo(GuestStatus.WAITING);
        assertThat(guest.getAccessToken()).isNull();
        assertThat(registry.listWaiting(meetingId)).containsExactly(guest);
    }

    @Test
    void autoAdmittedGuestIsAdmittedImmediately() {
        WaitingGuest host = registry.putIfAbsent(meetingId, UUID.randomUUID(), "Анна", true, true);

        assertThat(host.getStatus()).isEqualTo(GuestStatus.ADMITTED);
        assertThat(registry.listWaiting(meetingId)).isEmpty();
        assertThat(registry.listAdmitted(meetingId)).containsExactly(host);
    }

    @Test
    void repeatedJoinReturnsTheSameEntry() {
        UUID userId = UUID.randomUUID();
        WaitingGuest first = registry.putIfAbsent(meetingId, userId, "Олег", false, false);
        WaitingGuest second = registry.putIfAbsent(meetingId, userId, "Олег", false, true);

        assertThat(second).isSameAs(first);
        assertThat(second.getStatus()).isEqualTo(GuestStatus.WAITING);
    }

    @Test
    void guestAwaitingHostIsNotInRegularQueue() {
        WaitingGuest guest = registry.putIfAbsent(meetingId, UUID.randomUUID(), "Олег", false, false);
        guest.setAwaitingHost(true);

        assertThat(registry.listWaiting(meetingId)).isEmpty();
        assertThat(registry.listAwaitingHost(meetingId)).containsExactly(guest);
    }

    @Test
    void admittingGuestStoresAccessToken() {
        WaitingGuest guest = registry.putIfAbsent(meetingId, UUID.randomUUID(), "Олег", false, false);
        guest.admit("token");

        assertThat(guest.getStatus()).isEqualTo(GuestStatus.ADMITTED);
        assertThat(guest.getAccessToken()).isEqualTo("token");
        assertThat(registry.listAdmitted(meetingId)).containsExactly(guest);
    }

    @Test
    void deniedGuestLeavesTheQueue() {
        WaitingGuest guest = registry.putIfAbsent(meetingId, UUID.randomUUID(), "Олег", false, false);
        guest.deny();

        assertThat(guest.getStatus()).isEqualTo(GuestStatus.DENIED);
        assertThat(registry.listWaiting(meetingId)).isEmpty();
    }

    @Test
    void removedGuestIsNoLongerFound() {
        UUID userId = UUID.randomUUID();
        registry.putIfAbsent(meetingId, userId, "Олег", false, false);
        registry.remove(meetingId, userId);

        assertThat(registry.find(meetingId, userId)).isEmpty();
    }

    @Test
    void meetingsAreIsolatedAndClearRemovesEveryone() {
        UUID otherMeeting = UUID.randomUUID();
        registry.putIfAbsent(meetingId, UUID.randomUUID(), "Олег", false, false);
        registry.putIfAbsent(otherMeeting, UUID.randomUUID(), "Ірина", false, false);

        registry.clear(meetingId);

        assertThat(registry.listWaiting(meetingId)).isEmpty();
        assertThat(registry.listWaiting(otherMeeting)).hasSize(1);
    }
}
