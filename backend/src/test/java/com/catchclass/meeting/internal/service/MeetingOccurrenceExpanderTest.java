package com.catchclass.meeting.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.catchclass.meeting.internal.entity.RecurrenceRule;
import com.catchclass.meeting.internal.service.MeetingOccurrenceExpander.Occurrence;

/** Модульні тести розгортання повторюваних занять у конкретні проведення. */
class MeetingOccurrenceExpanderTest {

    private static Instant t(String iso) {
        return Instant.parse(iso);
    }

    @Test
    void singleMeetingInsideWindowGivesOneOccurrence() {
        List<Occurrence> result = MeetingOccurrenceExpander.expand(
                t("2026-03-02T10:00:00Z"), 60, RecurrenceRule.NONE, null,
                t("2026-03-01T00:00:00Z"), t("2026-03-31T23:59:59Z"));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).start()).isEqualTo(t("2026-03-02T10:00:00Z"));
        assertThat(result.get(0).end()).isEqualTo(t("2026-03-02T11:00:00Z"));
    }

    @Test
    void singleMeetingOutsideWindowGivesNothing() {
        List<Occurrence> result = MeetingOccurrenceExpander.expand(
                t("2026-03-02T10:00:00Z"), 60, RecurrenceRule.NONE, null,
                t("2026-04-01T00:00:00Z"), t("2026-04-30T23:59:59Z"));

        assertThat(result).isEmpty();
    }

    @Test
    void occurrenceStartedBeforeWindowButStillRunningIsIncluded() {
        List<Occurrence> result = MeetingOccurrenceExpander.expand(
                t("2026-03-01T23:30:00Z"), 60, RecurrenceRule.NONE, null,
                t("2026-03-02T00:00:00Z"), t("2026-03-02T23:00:00Z"));

        assertThat(result).hasSize(1); // закінчується о 00:30, тобто вже всередині вікна
    }

    @Test
    void weeklyMeetingRepeatsEverySevenDays() {
        List<Occurrence> result = MeetingOccurrenceExpander.expand(
                t("2026-03-02T10:00:00Z"), 90, RecurrenceRule.WEEKLY, null,
                t("2026-03-02T00:00:00Z"), t("2026-03-23T23:59:59Z"));

        assertThat(result).hasSize(4); // 2, 9, 16 і 23 березня
        for (int i = 1; i < result.size(); i++) {
            assertThat(Duration.between(result.get(i - 1).start(), result.get(i).start())).isEqualTo(Duration.ofDays(7));
        }
    }

    @Test
    void monthlyMeetingRepeatsOnTheSameDayOfEachMonth() {
        List<Occurrence> result = MeetingOccurrenceExpander.expand(
                t("2026-01-15T10:00:00Z"), 60, RecurrenceRule.MONTHLY, null,
                t("2026-01-01T00:00:00Z"), t("2026-04-30T23:59:59Z"));

        assertThat(result).extracting(Occurrence::start).containsExactly(
                t("2026-01-15T10:00:00Z"), t("2026-02-15T10:00:00Z"),
                t("2026-03-15T10:00:00Z"), t("2026-04-15T10:00:00Z"));
    }

    @Test
    void recurrenceEndDateStopsTheSeries() {
        List<Occurrence> result = MeetingOccurrenceExpander.expand(
                t("2026-03-02T10:00:00Z"), 60, RecurrenceRule.WEEKLY, t("2026-03-20T00:00:00Z"),
                t("2026-03-01T00:00:00Z"), t("2026-12-31T23:59:59Z"));

        assertThat(result).hasSize(3); // 2, 9 і 16 березня; 23-го вже після кінцевої дати
    }

    @Test
    void occurrenceEndIsStartPlusDuration() {
        List<Occurrence> result = MeetingOccurrenceExpander.expand(
                t("2026-03-02T10:00:00Z"), 45, RecurrenceRule.NONE, null,
                t("2026-03-01T00:00:00Z"), t("2026-03-31T23:59:59Z"));

        assertThat(Duration.between(result.get(0).start(), result.get(0).end())).isEqualTo(Duration.ofMinutes(45));
    }

    @Test
    void seriesWithoutEndDateIsCappedBySafetyLimit() {
        List<Occurrence> result = MeetingOccurrenceExpander.expand(
                t("2026-01-01T10:00:00Z"), 60, RecurrenceRule.WEEKLY, null,
                t("2026-01-01T00:00:00Z"), t("2036-01-01T00:00:00Z"));

        assertThat(result).hasSize(500); // запобіжник від нескінченного циклу
    }
}
