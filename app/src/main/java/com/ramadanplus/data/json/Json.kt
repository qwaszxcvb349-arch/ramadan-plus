package com.ramadanplus.data.json

/**
 * A small, strict JSON reader and writer for the backend wire format.
 *
 * The app module has no JSON library on its dependency list, and `org.json` exists only as a
 * throwing stub in JVM unit tests, so the contract's JSON is read and written here in plain
 * Kotlin and tested directly. It handles exactly what the API specification sends: objects,
 * arrays, strings, numbers, booleans and null.
 */
sealed interface JsonValue {
    data object Null : JsonValue
    data class Bool(val value: Boolean) : JsonValue
    data class Num(val value: Double) : JsonValue
    data class Str(val value: String) : JsonValue
    data class Arr(val items: List<JsonValue>) : JsonValue
    data class Obj(val fields: Map<String, JsonValue>) : JsonValue
}

class JsonException(message: String) : Exception(message)

// --- reading -------------------------------------------------------------------------------

fun JsonValue.objectOrNull(name: String): JsonValue.Obj? = field(name) as? JsonValue.Obj

fun JsonValue.field(name: String): JsonValue? = (this as? JsonValue.Obj)?.fields?.get(name)

fun JsonValue.string(name: String): String? = (field(name) as? JsonValue.Str)?.value

fun JsonValue.requiredString(name: String): String =
    string(name) ?: throw JsonException("missing string field \"$name\"")

fun JsonValue.int(name: String, fallback: Int = 0): Int =
    (field(name) as? JsonValue.Num)?.value?.toInt() ?: fallback

fun JsonValue.long(name: String, fallback: Long = 0L): Long =
    (field(name) as? JsonValue.Num)?.value?.toLong() ?: fallback

/** Reads an integer, or null when the field is absent, null, or not a number. */
fun JsonValue.intOrNull(name: String): Int? = (field(name) as? JsonValue.Num)?.value?.toInt()

/** Reads an integer, or null when the field is absent, null, or not a number. */
fun JsonValue.intOrNull(name: String): Int? = (field(name) as? JsonValue.Num)?.value?.toInt()

fun JsonValue.boolean(name: String, fallback: Boolean = false): Boolean =
    (field(name) as? JsonValue.Bool)?.value ?: fallback

fun JsonValue.array(name: String): List<JsonValue> =
    (field(name) as? JsonValue.Arr)?.items ?: emptyList()

/** Reads a nested object, or null when the field is absent or null. */
fun JsonValue.nested(name: String): JsonValue? = when (val value = field(name)) {
    null, JsonValue.Null -> null
    else -> value
}

// --- writing -------------------------------------------------------------------------------

/** Builds an object, dropping null fields: the contract treats an absent field as "not set". */
fun jsonObject(vararg fields: Pair<String, JsonValue?>): JsonValue.Obj {
    val out = LinkedHashMap<String, JsonValue>(fields.size)
    for ((key, value) in fields) {
        if (value != null && value != JsonValue.Null) out[key] = value
    }
    return JsonValue.Obj(out)
}

fun jsonString(value: String?): JsonValue = if (value == null) JsonValue.Null else JsonValue.Str(value)

fun jsonNumber(value: Int): JsonValue = JsonValue.Num(value.toDouble())

fun jsonLong(value: Long): JsonValue = JsonValue.Num(value.toDouble())

fun jsonBool(value: Boolean): JsonValue = JsonValue.Bool(value)

fun jsonArray(items: List<JsonValue>): JsonValue = JsonValue.Arr(items)

fun JsonValue.toJsonString(): String = buildString { appendJson(this, this@toJsonString) }

private fun appendJson(out: StringBuilder, value: JsonValue) {
    when (value) {
        JsonValue.Null -> out.append("null")
        is JsonValue.Bool -> out.append(if (value.value) "true" else "false")
        is JsonValue.Num -> out.append(numberText(value.value))
        is JsonValue.Str -> appendString(out, value.value)
        is JsonValue.Arr -> {
            out.append('[')
            value.items.forEachIndexed { index, item ->
                if (index > 0) out.append(',')
                appendJson(out, item)
            }
            out.append(']')
        }
        is JsonValue.Obj -> {
            out.append('{')
            var first = true
            for ((key, item) in value.fields) {
                if (!first) out.append(',')
                first = false
                appendString(out, key)
                out.append(':')
                appendJson(out, item)
            }
            out.append('}')
        }
    }
}

private fun numberText(value: Double): String {
    if (value.isNaN() || value.isInfinite()) throw JsonException("not a JSON number: $value")
    val asLong = value.toLong()
    return if (asLong.toDouble() == value && asLong in -9_007_199_254_740_992L..9_007_199_254_740_992L) {
        asLong.toString()
    } else {
        value.toString()
    }
}

private fun appendString(out: StringBuilder, text: String) {
    out.append('"')
    for (char in text) {
        when (char) {
            '"' -> out.append("\\\"")
            '\\' -> out.append("\\\\")
            '\n' -> out.append("\\n")
            '\r' -> out.append("\\r")
            '\t' -> out.append("\\t")
            '\b' -> out.append("\\b")
            '\u000C' -> out.append("\\f")
            else -> if (char < ' ') out.append("\\u").append(char.code.toString(16).padStart(4, '0')) else out.append(char)
        }
    }
    out.append('"')
}

// --- parsing -------------------------------------------------------------------------------

object Json {

    /** Parses one JSON document. Throws [JsonException] on anything malformed. */
    fun parse(text: String): JsonValue {
        val parser = Parser(text)
        val value = parser.value()
        parser.skipWhitespace()
        if (!parser.atEnd()) throw JsonException("unexpected trailing content at ${parser.position()}")
        return value
    }

    /** Parses and returns null instead of throwing, for callers that only want a best effort. */
    fun parseOrNull(text: String): JsonValue? = try {
        parse(text)
    } catch (error: JsonException) {
        null
    }

    private class Parser(private val text: String) {
        private var index = 0
        private var depth = 0

        fun atEnd(): Boolean = index >= text.length

        fun position(): Int = index

        fun skipWhitespace() {
            while (index < text.length && text[index].isJsonWhitespace()) index++
        }

        fun value(): JsonValue {
            skipWhitespace()
            if (atEnd()) throw JsonException("unexpected end of input")
            return when (text[index]) {
                '{' -> objectValue()
                '[' -> arrayValue()
                '"' -> JsonValue.Str(stringValue())
                't' -> literal("true", JsonValue.Bool(true))
                'f' -> literal("false", JsonValue.Bool(false))
                'n' -> literal("null", JsonValue.Null)
                else -> numberValue()
            }
        }

        private fun objectValue(): JsonValue.Obj {
            enter()
            index++ // {
            val fields = LinkedHashMap<String, JsonValue>()
            skipWhitespace()
            if (!atEnd() && text[index] == '}') {
                index++
                leave()
                return JsonValue.Obj(fields)
            }
            while (true) {
                skipWhitespace()
                if (atEnd() || text[index] != '"') throw JsonException("expected a field name at $index")
                val name = stringValue()
                skipWhitespace()
                if (atEnd() || text[index] != ':') throw JsonException("expected ':' at $index")
                index++
                fields[name] = value()
                skipWhitespace()
                if (atEnd()) throw JsonException("unexpected end inside an object")
                when (text[index]) {
                    ',' -> index++
                    '}' -> {
                        index++
                        leave()
                        return JsonValue.Obj(fields)
                    }
                    else -> throw JsonException("expected ',' or '}' at $index")
                }
            }
        }

        private fun arrayValue(): JsonValue.Arr {
            enter()
            index++ // [
            val items = ArrayList<JsonValue>()
            skipWhitespace()
            if (!atEnd() && text[index] == ']') {
                index++
                leave()
                return JsonValue.Arr(items)
            }
            while (true) {
                items += value()
                skipWhitespace()
                if (atEnd()) throw JsonException("unexpected end inside an array")
                when (text[index]) {
                    ',' -> index++
                    ']' -> {
                        index++
                        leave()
                        return JsonValue.Arr(items)
                    }
                    else -> throw JsonException("expected ',' or ']' at $index")
                }
            }
        }

        private fun stringValue(): String {
            if (atEnd() || text[index] != '"') throw JsonException("expected a string at $index")
            index++
            val out = StringBuilder()
            while (true) {
                if (atEnd()) throw JsonException("unterminated string")
                when (val char = text[index]) {
                    '"' -> {
                        index++
                        return out.toString()
                    }
                    '\\' -> {
                        index++
                        if (atEnd()) throw JsonException("unterminated escape")
                        when (val escape = text[index]) {
                            '"' -> out.append('"')
                            '\\' -> out.append('\\')
                            '/' -> out.append('/')
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                if (index + 4 >= text.length) throw JsonException("truncated \\u escape")
                                val hex = text.substring(index + 1, index + 5)
                                val code = hex.toIntOrNull(16) ?: throw JsonException("bad \\u escape: $hex")
                                out.append(code.toChar())
                                index += 4
                            }
                            else -> throw JsonException("unknown escape \\$escape")
                        }
                        index++
                    }
                    else -> {
                        if (char < ' ') throw JsonException("control character in a string at $index")
                        out.append(char)
                        index++
                    }
                }
            }
        }

        private fun numberValue(): JsonValue.Num {
            val start = index
            if (!atEnd() && (text[index] == '-' || text[index] == '+')) index++
            var digits = 0
            while (!atEnd() && text[index].isDigit()) {
                index++
                digits++
            }
            if (!atEnd() && text[index] == '.') {
                index++
                while (!atEnd() && text[index].isDigit()) {
                    index++
                    digits++
                }
            }
            if (digits == 0) throw JsonException("expected a number at $start")
            if (!atEnd() && (text[index] == 'e' || text[index] == 'E')) {
                index++
                if (!atEnd() && (text[index] == '-' || text[index] == '+')) index++
                var exponentDigits = 0
                while (!atEnd() && text[index].isDigit()) {
                    index++
                    exponentDigits++
                }
                if (exponentDigits == 0) throw JsonException("bad exponent at $start")
            }
            val raw = text.substring(start, index)
            val number = raw.toDoubleOrNull() ?: throw JsonException("bad number: $raw")
            return JsonValue.Num(number)
        }

        private fun literal(word: String, value: JsonValue): JsonValue {
            if (!text.startsWith(word, index)) throw JsonException("expected \"$word\" at $index")
            index += word.length
            return value
        }

        private fun enter() {
            depth++
            if (depth > MAX_DEPTH) throw JsonException("nesting deeper than $MAX_DEPTH")
        }

        private fun leave() {
            depth--
        }
    }

    private const val MAX_DEPTH = 64
}

private fun Char.isJsonWhitespace(): Boolean = this == ' ' || this == '\t' || this == '\n' || this == '\r'
