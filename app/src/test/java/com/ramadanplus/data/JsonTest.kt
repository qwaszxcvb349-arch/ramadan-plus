package com.ramadanplus.data

import com.ramadanplus.data.json.Json
import com.ramadanplus.data.json.JsonException
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.long
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.requiredString
import com.ramadanplus.data.json.string
import com.ramadanplus.data.json.toJsonString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class JsonTest {

    @Test
    fun `reads the error envelope the contract uses`() {
        val parsed = Json.parse(
            """{"error":{"code":"validation_failed","message":"bad","fields":{"username":"taken"}}}""",
        )
        val error = parsed.objectOrNull("error")!!
        assertEquals("validation_failed", error.string("code"))
        assertEquals("bad", error.string("message"))
        assertEquals("taken", error.objectOrNull("fields")?.string("username"))
    }

    @Test
    fun `reads nested arrays, numbers, booleans and nulls`() {
        val parsed = Json.parse("""{"items":[{"seq":42,"state":null,"mine":true}],"next_cursor":null}""")
        val item = parsed.array("items").single()
        assertEquals(42L, item.long("seq"))
        assertEquals(42, item.int("seq"))
        assertTrue(item.boolean("mine"))
        assertNull(item.string("state"))
        assertNull(parsed.string("next_cursor"))
    }

    @Test
    fun `keeps Arabic text and escapes intact`() {
        val parsed = Json.parse("""{"name":"رمضان بلس","quote":"a \"b\" \\ c\n"}""")
        assertEquals("رمضان بلس", parsed.string("name"))
        assertEquals("a \"b\" \\ c\n", parsed.string("quote"))
    }

    @Test
    fun `decodes unicode escapes, including a surrogate pair`() {
        val parsed = Json.parse("""{"text":"\u0645\u0631\u062d\u0628\u0627 \ud83c\udf19"}""")
        assertEquals("مرحبا \uD83C\uDF19", parsed.string("text"))
    }

    @Test
    fun `a missing required field is an error, not an empty string`() {
        try {
            Json.parse("""{"id":null}""").requiredString("id")
            fail("expected a JsonException for a missing string")
        } catch (expected: JsonException) {
            assertTrue(expected.message!!.contains("id"))
        }
    }

    @Test
    fun `rejects trailing content and bad escapes`() {
        try {
            Json.parse("""{"a":1} {"b":2}""")
            fail("expected a JsonException for trailing content")
        } catch (expected: JsonException) {
            Unit
        }
        try {
            Json.parse("""{"a":"\q"}""")
            fail("expected a JsonException for an unknown escape")
        } catch (expected: JsonException) {
            Unit
        }
    }

    @Test
    fun `refuses nesting deep enough to overflow the stack`() {
        val deep = "[".repeat(200) + "]".repeat(200)
        try {
            Json.parse(deep)
            fail("expected a JsonException for excessive nesting")
        } catch (expected: JsonException) {
            assertTrue(expected.message!!.contains("nesting"))
        }
    }

    @Test
    fun `writes back what it read`() {
        val source = """{"a":"رمضان","b":[1,2,3],"c":true,"d":null,"e":{"f":"g"}}"""
        val written = Json.parse(source).toJsonString()
        assertEquals(source, written)
        assertEquals(Json.parse(source), Json.parse(written))
    }

    @Test
    fun `writes integral numbers without a decimal point`() {
        assertEquals("""{"n":42}""", Json.parse("""{"n":42.0}""").toJsonString())
        assertEquals("""{"n":0.5}""", Json.parse("""{"n":0.5}""").toJsonString())
    }

    @Test
    fun `parseOrNull returns null instead of throwing`() {
        assertNull(Json.parseOrNull("<html>502 Bad Gateway</html>"))
        assertNull(Json.parseOrNull(""))
        assertEquals(JsonValue.Null, Json.parseOrNull("null"))
    }
}
