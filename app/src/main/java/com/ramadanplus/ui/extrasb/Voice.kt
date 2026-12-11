package com.ramadanplus.ui.extrasb

/**
 * المساعد الصوتي - the voice assistant.
 *
 * The assistant already answers in text; this is the same conversation with a microphone in front
 * of it and a voice behind it. Nothing here decides what is religiously correct: the question goes
 * to the same server endpoint, the answer comes back with the same sources and the same Arabic
 * disclaimer, and the voice reads exactly what the screen shows - the disclaimer included, because
 * an answer that needs a specialist must not lose that sentence on the way to being spoken.
 *
 * The phases are the ones a person experiences: the app listens, it thinks, it speaks, or it says
 * what went wrong. A recogniser that hears nothing is not an error to shout about; it says so and
 * returns to listening.
 */
enum class VoicePhase {
    Idle,
    Listening,
    Thinking,
    Speaking,
    Failed,
}

/** Everything the voice screen draws. */
data class VoiceState(
    val phase: VoicePhase = VoicePhase.Idle,
    val question: String = "",
    val answer: String = "",
    val sourcesAr: List<String> = emptyList(),
    val disclaimerAr: String? = null,
    val declined: Boolean = false,
    val errorAr: String? = null,
    val canRetry: Boolean = false,
) {
    val listening: Boolean get() = phase == VoicePhase.Listening

    val busy: Boolean get() = phase == VoicePhase.Thinking || phase == VoicePhase.Speaking

    /** The microphone is offered again once nothing is being listened to or spoken. */
    val canListen: Boolean get() = phase == VoicePhase.Idle || phase == VoicePhase.Failed

    val hasAnswer: Boolean get() = answer.isNotBlank()

    val statusAr: String
        get() = when (phase) {
            VoicePhase.Idle -> if (hasAnswer) "اسأل مرة أخرى متى شئت." else "اضغط الميكروفون واسأل بصوتك."
            VoicePhase.Listening -> "أستمع إليك…"
            VoicePhase.Thinking -> "أبحث عن إجابة…"
            VoicePhase.Speaking -> "أقرأ الإجابة."
            VoicePhase.Failed -> errorAr ?: "تعذّر الاستماع."
        }
}

/**
 * Why a voice turn stopped, in the words a person understands.
 *
 * The Android recogniser reports integer codes; the screen maps them to these keys, so the copy
 * lives in one testable place and the platform constants stay in the platform file.
 */
object VoiceFailures {

    const val NO_SPEECH = "no_speech"
    const val NO_MATCH = "no_match"
    const val NETWORK = "network"
    const val BUSY = "busy"
    const val PERMISSION = "permission"
    const val UNAVAILABLE = "unavailable"
    const val AUDIO = "audio"
    const val CLIENT = "client"
    const val SERVER = "server"
    const val OFFLINE = "offline"

    fun copyAr(kind: String): String = when (kind) {
        NO_SPEECH -> "لم أسمع شيئًا. جرّب مرة أخرى."
        NO_MATCH -> "لم أفهم الكلام. أعد السؤال بوضوح."
        NETWORK -> "التعرّف على الكلام يحتاج اتصالًا بالشبكة الآن."
        BUSY -> "الميكروفون مشغول. انتظر لحظة ثم جرّب."
        PERMISSION -> "التطبيق يحتاج إذن الميكروفون لتسمع سؤالك."
        UNAVAILABLE -> "التعرّف على الكلام غير متاح على هذا الجهاز."
        AUDIO -> "تعذّر تشغيل الميكروفون."
        CLIENT -> "تعذّر بدء الاستماع."
        SERVER -> "الخادم لم يجب على السؤال."
        OFFLINE -> "لا اتصال بالشبكة الآن."
        else -> "تعذّر إتمام الطلب."
    }
}

/** What the voice says, and how the screen describes the sources it is not reading aloud. */
object VoiceSpeech {

    /**
     * The sentence to speak for an answer.
     *
     * The answer first, then the disclaimer when the server sent one. The sources are not read
     * out: they are references a person reads, and a screen reader spelling out a collection and a
     * number is noise. The screen still shows them.
     */
    fun toSpeak(answer: String, disclaimerAr: String?): String {
        val spoken = answer.trim()
        val note = disclaimerAr?.trim().orEmpty()
        return when {
            spoken.isEmpty() -> note
            note.isEmpty() -> spoken
            else -> spoken + " " + note
        }
    }

    /** "مع مصدرين" - how many sources an answer rests on, said in Arabic. */
    fun sourcesAr(count: Int): String = when {
        count <= 0 -> "بلا مصادر"
        count == 1 -> "مع مصدر واحد"
        count == 2 -> "مع مصدرين"
        count in 3..10 -> "مع " + ExtrasBNumbers.digits(count) + " مصادر"
        else -> "مع " + ExtrasBNumbers.digits(count) + " مصدرًا"
    }

    /** The state after a question came back with an answer. */
    fun answered(answer: String, sources: List<String>, disclaimerAr: String?, declined: Boolean): VoiceState =
        VoiceState(
            phase = VoicePhase.Speaking,
            answer = answer,
            sourcesAr = sources,
            disclaimerAr = disclaimerAr,
            declined = declined,
            errorAr = null,
            canRetry = false,
        )

    /** The state after a question could not be asked or answered. */
    fun failed(kind: String, question: String = ""): VoiceState = VoiceState(
        phase = VoicePhase.Failed,
        question = question,
        errorAr = VoiceFailures.copyAr(kind),
        canRetry = true,
    )
}
