package com.ramadanplus.data.media

/**
 * What the service accepts as media, checked on the phone before anything is uploaded.
 *
 * The server sniffs the bytes itself and refuses a file whose contents do not match its claimed
 * type, so this is not the gate - it is the same rule applied early, so a person learns that a
 * file is too large or is not an image before spending their data on sending it.
 *
 * The magic numbers are the server's own list (`ramadan-plus-backend/src/routes/media.ts`). They
 * are repeated here rather than guessed: a client that invented its own list would either refuse
 * a file the server takes or upload one it drops.
 */
object MediaTypes {

    const val IMAGE = "image"
    const val VOICE = "voice"
    const val STICKER = "sticker"

    /** The three kinds the contract accepts, in the order the attach sheet offers them. */
    val KINDS = listOf(IMAGE, VOICE, STICKER)

    /** The service's defaults, from `GET /v1/config`; it may lower them, never raise them silently. */
    const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
    const val MAX_VOICE_BYTES = 5 * 1024 * 1024
    const val MAX_STICKER_BYTES = 1 * 1024 * 1024

    fun limitFor(kind: String): Int = when (kind) {
        IMAGE -> MAX_IMAGE_BYTES
        VOICE -> MAX_VOICE_BYTES
        STICKER -> MAX_STICKER_BYTES
        else -> 0
    }

    fun allowedMime(kind: String): Set<String> = when (kind) {
        IMAGE -> setOf("image/jpeg", "image/png", "image/webp")
        VOICE -> setOf("audio/mp4", "audio/m4a", "audio/aac", "audio/mpeg", "audio/ogg")
        STICKER -> setOf("image/webp", "image/png")
        else -> emptySet()
    }

    /**
     * The real type of a file, from its first bytes, or null when it is none of the accepted ones.
     *
     * A file's name and its declared content type are claims by whoever made it; the bytes are not.
     */
    fun sniff(bytes: ByteArray): String? {
        fun startsWith(vararg signature: Int): Boolean =
            bytes.size >= signature.size && signature.indices.all { bytes[it] == signature[it].toByte() }

        if (startsWith(0xFF, 0xD8, 0xFF)) return "image/jpeg"
        if (startsWith(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) return "image/png"
        if (startsWith(0x52, 0x49, 0x46, 0x46) && bytes.size >= 12 &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        ) {
            return "image/webp"
        }
        if (startsWith(0x4F, 0x67, 0x67, 0x53)) return "audio/ogg"
        if (startsWith(0x49, 0x44, 0x33)) return "audio/mpeg"
        if (bytes.size >= 8 && bytes[4] == 'f'.code.toByte() && bytes[5] == 't'.code.toByte() &&
            bytes[6] == 'y'.code.toByte() && bytes[7] == 'p'.code.toByte()
        ) {
            return "audio/mp4"
        }
        if (startsWith(0xFF, 0xFB) || startsWith(0xFF, 0xF3) || startsWith(0xFF, 0xF2)) return "audio/mpeg"
        if (startsWith(0xFF, 0xF1) || startsWith(0xFF, 0xF9)) return "audio/aac"
        return null
    }

    /** Why this file cannot be sent as [kind], or null when it can. */
    fun check(kind: String, bytes: ByteArray): String? {
        if (kind !in KINDS) return "$kind is not a media kind"
        if (bytes.isEmpty()) return "the file is empty"
        val limit = limitFor(kind)
        if (bytes.size > limit) return "the file is larger than the ${limit / (1024 * 1024)} MB limit"
        val mime = sniff(bytes) ?: return "the file is not a type this app can send"
        if (mime !in allowedMime(kind)) return "$mime cannot be sent as $kind"
        return null
    }
}
