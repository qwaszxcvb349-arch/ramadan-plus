package com.ramadanplus.monitoring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * The queue has to survive the three things that actually happen to it: the same failure over and
 * over, a phone that never reaches the backend, and a file that is half written when the process
 * dies. It is also the one place that touches what a person's phone recorded, so the redaction is
 * tested rather than trusted.
 */
class ErrorQueueTest {

    @get:Rule
    val temporary = TemporaryFolder()

    private fun queue(
        maxEvents: Int = ErrorQueue.DEFAULT_MAX_EVENTS,
        window: Long = ErrorQueue.DEDUPE_WINDOW_MILLIS,
    ): ErrorQueue = ErrorQueue(File(temporary.newFolder(), "queue.log"), maxEvents = maxEvents, dedupeWindowMillis = window)

    @Test fun aRepeatInsideTheWindowRaisesTheCountInsteadOfAddingARow() {
        val queue = queue()
        queue.append(ErrorEvent(at = 1_000, kind = "network", message = "GET /v1/points did not complete"))
        queue.append(ErrorEvent(at = 2_000, kind = "network", message = "GET /v1/points did not complete"))

        val pending = queue.pending()
        assertEquals(1, pending.size)
        assertEquals(2, pending[0].count)
        assertEquals(2_000L, pending[0].at)
    }

    @Test fun aRepeatOutsideTheWindowIsANewRow() {
        val queue = queue(window = 10_000)
        queue.append(ErrorEvent(at = 1_000, kind = "network", message = "GET /v1/points did not complete"))
        queue.append(ErrorEvent(at = 60_000, kind = "network", message = "GET /v1/points did not complete"))
        assertEquals(2, queue.pending().size)
    }

    @Test fun aDifferentKindIsNeverCollapsedIntoTheSameRow() {
        val queue = queue()
        queue.append(ErrorEvent(at = 1_000, kind = "network", message = "same words"))
        queue.append(ErrorEvent(at = 1_000, kind = "playback", message = "same words"))
        assertEquals(2, queue.pending().size)
    }

    @Test fun theOldestRowGoesFirstWhenTheCapIsReached() {
        val queue = queue(maxEvents = 3)
        (1..5).forEach { index ->
            queue.append(ErrorEvent(at = index.toLong(), kind = "crash", message = "failure $index"))
        }
        val pending = queue.pending()
        assertEquals(3, pending.size)
        assertEquals("failure 3", pending[0].message)
        assertEquals("failure 5", pending[2].message)
    }

    @Test fun onlyTheEchoedIdsAreRemovedFromTheQueue() {
        val queue = queue()
        queue.append(ErrorEvent(at = 1, kind = "crash", message = "one"))
        val posted = queue.pending()
        queue.append(ErrorEvent(at = 2, kind = "crash", message = "two"))

        queue.acknowledge(setOf(posted.single().id))

        val left = queue.pending()
        assertEquals(1, left.size)
        assertEquals("two", left[0].message)
    }

    @Test fun anAnswerThatEchoesNoIdsKeepsTheWholeBatch() {
        // This is the deployed route's 202 for a body it does not recognise. Deleting on it would
        // lose every row the reporter exists to collect.
        val queue = queue()
        queue.append(ErrorEvent(at = 1, kind = "crash", message = "one"))
        queue.append(ErrorEvent(at = 2, kind = "crash", message = "two"))
        val batch = queue.pending()

        val stored = ErrorQueue.echoedIdsIn("{\"stored\":0,\"status\":\"accepted\"}", batch)
        queue.acknowledge(stored)

        assertEquals("nothing was echoed, so nothing may be dropped", 2, queue.pending().size)
    }

    @Test fun anAnswerEchoingOneIdDropsOnlyThatRow() {
        val queue = queue()
        queue.append(ErrorEvent(at = 1, kind = "crash", message = "one"))
        queue.append(ErrorEvent(at = 2, kind = "crash", message = "two"))
        val batch = queue.pending()

        val body = "{\"events\":[{\"id\":\"" + batch[0].id + "\",\"stored\":true}]}"
        val stored = ErrorQueue.echoedIdsIn(body, batch)
        queue.acknowledge(stored)

        val left = queue.pending()
        assertEquals(1, left.size)
        assertEquals("two", left[0].message)
    }

    @Test fun anIdMentionedWithoutQuotesIsNotAnEcho() {
        // "unknown id <uuid>" in an error message must not be read as "stored".
        val queue = queue()
        queue.append(ErrorEvent(at = 1, kind = "crash", message = "one"))
        val batch = queue.pending()

        val body = "{\"error\":\"unknown id " + batch[0].id + "\"}"
        assertTrue(ErrorQueue.echoedIdsIn(body, batch).isEmpty())
        assertTrue(ErrorQueue.echoedIdsIn("", batch).isEmpty())
        assertTrue(ErrorQueue.echoedIdsIn("   ", batch).isEmpty())
    }

    @Test fun aRowKeepsItsIdWhenARepeatRaisesItsCount() {
        val queue = queue()
        queue.append(ErrorEvent(at = 1_000, kind = "network", message = "same"))
        val first = queue.pending().single()
        queue.append(ErrorEvent(at = 2_000, kind = "network", message = "same"))
        val second = queue.pending().single()
        assertEquals("a deduped row is the same row, so the id it was posted under still names it", first.id, second.id)
        assertEquals(2, second.count)
    }

    @Test fun aRowWrittenBeforeIdsExistedStillLoads() {
        val file = File(temporary.newFolder(), "queue.log")
        file.writeText("1700000000000\tcrash\t1\told row\t\tcrash|old row\n", Charsets.UTF_8)
        val row = ErrorQueue(file).pending().single()
        assertEquals("old row", row.message)
        assertTrue("a row without an id gets one so it can be acknowledged later", row.id.isNotBlank())
    }

    @Test fun aMessageWithTabsAndNewlinesComesBackExactly() {
        val queue = queue()
        val message = "line one\nline\ttwo \\ end"
        queue.append(ErrorEvent(at = 5, kind = "crash", message = message, detail = "a\nb"))
        val row = queue.pending().single()
        assertEquals(message, row.message)
        assertEquals("a\nb", row.detail)
    }

    @Test fun anEmptyQueueAndAMissingFileAreBothJustEmpty() {
        val queue = queue()
        assertTrue(queue.pending().isEmpty())
        assertEquals(0, queue.count())
    }

    @Test fun aHalfWrittenRowIsSkippedRatherThanCrashingTheReader() {
        val file = File(temporary.newFolder(), "queue.log")
        file.writeText("not-a-row\n1700000000000\tcrash\t1\tok\t\tcrash|ok\n", Charsets.UTF_8)
        val queue = ErrorQueue(file)
        val pending = queue.pending()
        assertEquals(1, pending.size)
        assertEquals("ok", pending[0].message)
    }

    @Test fun aUrlIsKeptWithoutItsQueryBecauseQueriesCarryCursorsAndKeys() {
        assertEquals(
            "https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1/points",
            ErrorQueue.redactUrl("https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1/points?cursor=abc&token=secret"),
        )
        assertEquals("https://host/v1/a", ErrorQueue.redactUrl("https://host/v1/a#frag"))
    }

    @Test fun credentialsInATextAreRedacted() {
        val redacted = ErrorQueue.redact(
            "Authorization: Bearer abcdefghijklmnop token=SECRET password=hunter2 eyJhbGciOiJI.eyJzdWIiOiIx.c2ln",
        )
        assertFalse("a bearer token survived", redacted.contains("abcdefghijklmnop"))
        assertFalse("a query token survived", redacted.contains("SECRET"))
        assertFalse("a password survived", redacted.contains("hunter2"))
        assertFalse("a jwt survived", redacted.contains("eyJhbGciOiJI"))
    }

    @Test fun aVeryLongDetailIsCutRatherThanFillingTheFile() {
        val long = "x".repeat(20_000)
        val redacted = ErrorQueue.redact(long, limit = 100)
        assertTrue(redacted.length <= 101)
        assertTrue(redacted.endsWith("…"))
    }

    @Test fun nothingIsRecordedWhenThereIsNoDetail() {
        val queue = queue()
        queue.append(ErrorEvent(at = 1, kind = "crash", message = "boom"))
        assertNull(queue.pending().single().detail)
    }
}
