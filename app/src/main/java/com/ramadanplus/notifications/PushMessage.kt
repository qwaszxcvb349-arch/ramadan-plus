package com.ramadanplus.notifications

import com.ramadanplus.BuildConfig
import com.ramadanplus.data.json.Json
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.long
import com.ramadanplus.data.json.string
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * One notification that arrived from the server, in the shape both candidate channels carry.
 *
 * The wire format is deliberately flat: five fields and a signature, so a payload can be read by a
 * human in a log, and so a signature covers exactly the fields that get drawn.
 *
 *     {"v":1,"kind":"gifts","title":"...","body":"...","sent_at":1765600000,"sig":"<hex>"}
 */
data class PushMessage(
    val kind: NotificationKind,
    val title: String,
    val body: String,
    val sentAtEpochSeconds: Long,
    val signature: String,
) {

    companion object {
        /** Bumped only if the signed fields change, because the version is inside the signature. */
        const val VERSION = 1
    }
}

/** The result of reading a payload off the wire. */
sealed interface PushParse {
    data class Ok(val message: PushMessage) : PushParse
    data class Rejected(val reasonAr: String) : PushParse
}

/**
 * HMAC-SHA256 over the fields that are drawn, so a payload cannot be edited on the way.
 *
 * This is what makes the ntfy path defensible: the topic is the password there, so anyone who
 * learns it can post to the phone. With a signature, a forged payload is dropped before anything is
 * shown. It is not a defence against someone who unpacks the APK and reads the key out of it, and
 * the docs say so instead of implying otherwise.
 */
object PushSigning {

    private const val ALGORITHM = "HmacSHA256"

    /**
     * The bytes that get signed. Field order and separators are part of the contract with the
     * server: a newline cannot appear in a kind key or a number, and the two free-text fields come
     * last, in order, so two different messages cannot produce the same canonical text.
     */
    fun canonical(message: PushMessage): String = buildString {
        append("v").append(PushMessage.VERSION).append('\n')
        append(message.kind.key).append('\n')
        append(message.sentAtEpochSeconds).append('\n')
        append(message.title).append('\n')
        append(message.body)
    }

    /** Lowercase hex HMAC-SHA256 of [text] under [secret]. Exposed for the RFC test vector. */
    fun hmacHex(secret: String, text: String): String {
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), ALGORITHM))
        return mac.doFinal(text.toByteArray(Charsets.UTF_8)).joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }

    /**
     * The signing key this build was given, or an empty string.
     *
     * It is injected at build time from CI's secret store rather than committed, because a key in the
     * repository is a key everyone can read. With no key the FCM path still works (Google
     * authenticates the sender) and the ntfy path refuses every payload.
     */
    fun secretFromBuild(): String = BuildConfig.PUSH_SIGNING_SECRET

    fun sign(secret: String, message: PushMessage): String = hmacHex(secret, canonical(message))

    /**
     * Constant-time comparison, so a wrong signature cannot be narrowed down by timing.
     */
    fun verify(secret: String, message: PushMessage): Boolean {
        val expected = sign(secret, message)
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            message.signature.lowercase().toByteArray(Charsets.UTF_8),
        )
    }
}

/**
 * Reads a payload. Everything that can be wrong with one is named, because "the notification did
 * not arrive" is not a bug report anyone can act on.
 */
fun parsePushMessage(payload: String): PushParse {
    val root: JsonValue = Json.parseOrNull(payload)
        ?: return PushParse.Rejected("الرسالة مش JSON صالح.")
    val version = root.long("v", fallback = -1L)
    if (version != PushMessage.VERSION.toLong()) {
        return PushParse.Rejected("نسخة الرسالة ($version) غير معروفة.")
    }
    val kindKey = root.string("kind") ?: return PushParse.Rejected("الرسالة مفيهاش نوع.")
    val kind = NotificationKind.fromKey(kindKey)
        ?: return PushParse.Rejected("نوع إشعار مش معروف: $kindKey")
    val title = root.string("title") ?: return PushParse.Rejected("الرسالة مفيهاش عنوان.")
    val body = root.string("body") ?: ""
    val sentAt = root.long("sent_at", fallback = -1L)
    if (sentAt < 0L) return PushParse.Rejected("الرسالة مفيهاش وقت إرسال.")
    val signature = root.string("sig") ?: return PushParse.Rejected("الرسالة مش موقّعة.")
    if (signature.length != 64) return PushParse.Rejected("التوقيع مش ٦٤ حرف.")
    return PushParse.Ok(
        PushMessage(kind = kind, title = title, body = body, sentAtEpochSeconds = sentAt, signature = signature),
    )
}

/** What to do with a payload that arrived. */
sealed interface PushOutcome {
    data class Show(val message: PushMessage) : PushOutcome
    data class Drop(val reasonAr: String) : PushOutcome
}

/**
 * The gate every arriving payload passes: a channel must exist, the payload must parse, the
 * signature must match, and the person must not have turned that kind off.
 *
 * This is the piece that makes the notification kinds real. The switch on the screen and the
 * decision here read the same [NotificationSettingsStore], so "off" means off and "on" means the
 * next payload of that kind is shown.
 */
class PushIntake(
    private val secret: String,
    private val settings: NotificationSettingsStore,
    private val channel: PushChannel,
) {

    fun accept(payload: String): PushOutcome {
        if (!channel.configured) {
            return PushOutcome.Drop("مفيش قناة إشعارات متصلة، فمفيش رسالة ممكن توصل أصلًا.")
        }
        // With no signing key the payload is still checked for shape and for the person's switch, but
        // the signature cannot be verified. That is only defensible where the channel itself
        // authenticates the sender: FCM accepts a send only from a credential of this project. On
        // ntfy the topic is the password, so an unsigned payload there is refused outright.
        if (secret.isBlank() && channel == PushChannel.Ntfy) {
            return PushOutcome.Drop("قناة ntfy محتاجة توقيع، ومفيش مفتاح توقيع في البناء ده.")
        }
        return when (val parsed = parsePushMessage(payload)) {
            is PushParse.Rejected -> PushOutcome.Drop(parsed.reasonAr)
            is PushParse.Ok -> {
                val message = parsed.message
                if (secret.isNotBlank() && !PushSigning.verify(secret, message)) {
                    PushOutcome.Drop("توقيع الرسالة مش مطابق، فالرسالة اترمت.")
                } else if (!settings.isOn(message.kind)) {
                    PushOutcome.Drop("نوع \"" + message.kind.labelAr + "\" مقفول من إعدادات الإشعارات.")
                } else {
                    PushOutcome.Show(message)
                }
            }
        }
    }
}
