package com.ramadanplus.data

import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.chat.ChatFrames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The frames the service pushes, parsed from the exact JSON its own serializer produces.
 *
 * These strings are copied from the shapes in `ramadan-plus-backend/src/routes/chat.ts` and
 * `src/lib/notify.ts`, because a parser tested against a shape the server does not send is a test
 * of nothing.
 */
class ChatFramesTest {

    @Test
    fun `a new message frame becomes the message the server stored`() {
        val frame = """
            {"event":"message.new","data":{"id":"m1","conversation_id":"c1","seq":7,
             "sender":{"user_id":"u2","display_name":"سارة","avatar_url":null,"deleted":false},
             "type":"voice","body":null,
             "media":{"id":"med_4","url":"https://host/v1/media/med_4","kind":"voice","mime_type":"audio/mp4"},
             "metadata":{"duration_ms":12000},"reply_to_message_id":null,"state":"sent",
             "created_at":"2026-12-11T10:00:00.000Z","edited_at":null,"deleted_at":null}}
        """.trimIndent()

        val event = ChatFrames.parse(frame)

        assertTrue(event is ChatEvent.NewMessage)
        val message = (event as ChatEvent.NewMessage).message
        assertEquals("m1", message.id)
        assertEquals("c1", message.conversationId)
        assertEquals(7L, message.seq)
        assertEquals("voice", message.type)
        assertEquals("med_4", message.media?.id)
        assertEquals("audio/mp4", message.media?.mimeType)
        assertEquals(12_000L, message.durationMs)
    }

    @Test
    fun `a read receipt frame carries the position and who read`() {
        val event = ChatFrames.parse("""{"event":"message.read","data":{"conversation_id":"c1","user_id":"u2","up_to_seq":9}}""")

        assertEquals(ChatEvent.ReadReceipt("c1", "u2", 9L), event)
    }

    @Test
    fun `a delete frame names the message that went`() {
        val event = ChatFrames.parse("""{"event":"message.deleted","data":{"conversation_id":"c1","message_id":"m1"}}""")

        assertEquals(ChatEvent.MessageDeleted("c1", "m1"), event)
    }

    @Test
    fun `typing frames are a start and a stop`() {
        val start = ChatFrames.parse("""{"event":"typing","data":{"conversation_id":"c1","user_id":"u2","state":"start"}}""")
        val stop = ChatFrames.parse("""{"event":"typing","data":{"conversation_id":"c1","user_id":"u2","state":"stop"}}""")

        assertEquals(ChatEvent.Typing("c1", "u2", true), start)
        assertEquals(ChatEvent.Typing("c1", "u2", false), stop)
    }

    @Test
    fun `the keepalive answer is recognised`() {
        assertEquals(ChatEvent.Pong, ChatFrames.parse("""{"event":"pong","data":{}}"""))
    }

    @Test
    fun `an event this version does not know is named, not guessed at`() {
        assertEquals(ChatEvent.Unknown("gift.received"), ChatFrames.parse("""{"event":"gift.received","data":{}}"""))
    }

    @Test
    fun `a frame that is not an event, or is missing its ids, is dropped`() {
        assertNull(ChatFrames.parse("not json at all"))
        assertNull(ChatFrames.parse("""{"data":{"conversation_id":"c1"}}"""))
        assertNull(ChatFrames.parse("""{"event":"message.read","data":{"conversation_id":"c1"}}"""))
        assertNull(ChatFrames.parse("""{"event":"message.new","data":{"id":"m1"}}"""))
    }
}
