package com.ramadanplus.ui.calls

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The words and numbers on the call screens, held still.
 *
 * The cases are the ones a person could be misled by: a timer that starts before the far side picked
 * up, a missed call drawn as an ordinary one, a counter that says the wrong number. The zone is UTC
 * in every call so the answers do not depend on the machine that runs them.
 */
class CallsFormatTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    /** 2026-12-13T18:40:00Z, the instant every case below is built around. */
    private val start = 1_797_187_200_000L

    private fun call(
        state: String = "ended",
        direction: String = "outgoing",
        startedAt: String? = "2026-12-13T18:40:00.000Z",
        duration: Long = 0L,
        kind: String = "audio",
    ) = CallInfo(
        id = "call-1",
        conversationId = "conv-1",
        kind = kind,
        state = state,
        direction = direction,
        peerUserId = "user-2",
        peerName = "سارة",
        startedAt = startedAt,
        answeredAt = "2026-12-13T18:40:05.000Z",
        endedAt = "2026-12-13T18:44:10.000Z",
        endedBy = "user-1",
        endReason = "hangup",
        durationSeconds = duration,
        ringSeconds = 5,
    )

    @Test
    fun digits_are_arabic_indic() {
        assertEquals("٠", CallsFormat.arabic(0))
        assertEquals("٥", CallsFormat.arabic(5))
        assertEquals("١٢", CallsFormat.arabic(12))
    }

    @Test
    fun the_live_timer_is_latin_and_padded() {
        // §٢٥ E2 asks for latin digits in the running timer, so a clock never reorders in Arabic.
        assertEquals("00:00", CallsFormat.timer(0))
        assertEquals("00:59", CallsFormat.timer(59))
        assertEquals("01:01", CallsFormat.timer(61))
        assertEquals("59:59", CallsFormat.timer(3599))
        assertEquals("1:01:01", CallsFormat.timer(3661))
        // A negative clock is not a clock; it clamps instead of printing a minus.
        assertEquals("00:00", CallsFormat.timer(-5))
    }

    @Test
    fun a_finished_duration_is_in_the_apps_own_digits() {
        assertEquals("٠:٠٥", CallsFormat.duration(5))
        assertEquals("٤:٠٥", CallsFormat.duration(245))
        assertEquals("١:٠١:٠١", CallsFormat.duration(3661))
        assertEquals("٠:٠٠", CallsFormat.duration(0))
    }

    @Test
    fun the_three_directions_have_three_words() {
        assertEquals("صادرة", CallsFormat.directionWord(CallDirection.Outgoing))
        assertEquals("واردة", CallsFormat.directionWord(CallDirection.Incoming))
        assertEquals("فائتة", CallsFormat.directionWord(CallDirection.Missed))
    }

    @Test
    fun the_state_words_come_from_the_server_state() {
        assertEquals("بيرن…", CallsFormat.stateWord(call(state = "ringing")))
        assertEquals("متصل", CallsFormat.stateWord(call(state = "answered")))
        assertEquals("رفض المكالمة", CallsFormat.stateWord(call(state = "declined")))
        assertEquals("مردش", CallsFormat.stateWord(call(state = "missed")))
        assertEquals("انتهت المكالمة", CallsFormat.stateWord(call(state = "ended")))
        // An unknown state is shown as it is rather than replaced with a comforting word.
        assertEquals("weird", CallsFormat.stateWord(call(state = "weird")))
    }

    @Test
    fun a_missed_call_is_missed_whatever_the_direction_was() {
        // The server marks the call missed; the row must not call it "outgoing" because I rang.
        assertEquals(CallDirection.Missed, call(state = "missed", direction = "outgoing").directionWord)
        assertEquals(CallDirection.Incoming, call(state = "ended", direction = "incoming").directionWord)
        assertEquals(CallDirection.Outgoing, call(state = "ended", direction = "outgoing").directionWord)
    }

    @Test
    fun the_history_line_carries_direction_time_and_length() {
        assertEquals(
            "صادرة · النهاردة ٦:٤٠ م",
            CallsFormat.historyLine(call(duration = 0), start, utc),
        )
        assertEquals(
            "صادرة · النهاردة ٦:٤٠ م · ٤:٠٥",
            CallsFormat.historyLine(call(duration = 245), start, utc),
        )
        // A missed call shows when it happened and never a duration: nothing was answered.
        assertEquals(
            "فائتة · النهاردة ٦:٤٠ م",
            CallsFormat.historyLine(call(state = "missed", duration = 0), start, utc),
        )
    }

    @Test
    fun a_call_with_no_readable_start_still_prints_its_direction() {
        assertEquals("واردة", CallsFormat.historyLine(call(direction = "incoming", startedAt = null), start, utc))
    }

    @Test
    fun the_details_line_names_the_kind_the_length_and_the_outcome() {
        assertEquals(
            "مكالمة صوتية · ٤:٠٥ · انتهت المكالمة",
            CallsFormat.detailsLine(call(duration = 245)),
        )
        assertEquals(
            "مكالمة فيديو · مردش",
            CallsFormat.detailsLine(call(state = "missed", kind = "video", duration = 0)),
        )
    }

    @Test
    fun the_selection_counter_reads_as_a_sentence() {
        assertEquals("٣ مختارين من ٨", CallsFormat.selectionCounter(3, 8))
        assertEquals("٠ مختارين من ٠", CallsFormat.selectionCounter(0, 0))
    }

    @Test
    fun the_participants_title_agrees_with_its_number() {
        assertEquals("مفيش مشاركين", CallsFormat.participantsTitle(0))
        assertEquals("مشارك واحد", CallsFormat.participantsTitle(1))
        assertEquals("مشاركين", CallsFormat.participantsTitle(2))
        assertEquals("٤ مشاركين", CallsFormat.participantsTitle(4))
    }

    @Test
    fun the_alphabet_letter_handles_arabic_latin_and_neither() {
        assertEquals("A", CallsFormat.sectionLetter("Ahmed"))
        assertEquals("م", CallsFormat.sectionLetter("محمد"))
        assertEquals("#", CallsFormat.sectionLetter("  "))
        assertEquals("#", CallsFormat.sectionLetter("7up"))
    }

    @Test
    fun iso_reading_matches_the_shape_the_server_sends() {
        assertEquals(start, CallsFormat.isoMillis("2026-12-13T18:40:00.000Z"))
        assertEquals(start, CallsFormat.isoMillis("2026-12-13T18:40:00Z"))
        assertEquals(start, CallsFormat.isoMillis("2026-12-13T18:40:00"))
        assertNull(CallsFormat.isoMillis(null))
        assertNull(CallsFormat.isoMillis("nope"))
        assertEquals("2026-12-13T18:40:00", CallsFormat.isoOf(start))
    }
}
