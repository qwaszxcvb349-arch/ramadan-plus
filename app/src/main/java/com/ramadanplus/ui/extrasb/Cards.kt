package com.ramadanplus.ui.extrasb

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.api.FriendsApi
import java.util.UUID

/**
 * بطاقات التهنئة - greeting cards.
 *
 * The prompt asks for greeting cards among the extras. A card here is two things: a design that
 * carries the occasion, and the person's own line on it. The card travels as a chat message of
 * type `card`, which the server already accepts, so it arrives in the same thread as everything
 * else and needs no new table on either side.
 *
 * Nothing on a card is a religious claim: the printed line is a greeting, and the words that
 * matter are the ones the sender writes. `CardComposer` refuses a card with no design or a line
 * longer than the message limit rather than sending something the server would cut.
 */
enum class CardOccasion(val key: String, val labelAr: String) {
    Ramadan("ramadan", "رمضان"),
    Eid("eid", "العيد"),
    Thanks("thanks", "شكر"),
    Congratulations("congrats", "تهنئة"),
}

/** One card a person can pick: the occasion, the greeting it prints, and what it says under it. */
data class CardDesign(
    val id: String,
    val occasion: CardOccasion,
    val titleAr: String,
    val lineAr: String,
)

object CardCatalogue {

    val all: List<CardDesign> = listOf(
        CardDesign(
            id = "ramadan_kareem",
            occasion = CardOccasion.Ramadan,
            titleAr = "رمضان كريم",
            lineAr = "كل عام وأنت بخير.",
        ),
        CardDesign(
            id = "eid_mubarak",
            occasion = CardOccasion.Eid,
            titleAr = "عيد مبارك",
            lineAr = "كل عام وأنت بخير.",
        ),
        CardDesign(
            id = "thanks_from_the_heart",
            occasion = CardOccasion.Thanks,
            titleAr = "شكرًا من القلب",
            lineAr = "شكرًا لك على وقفتك معي.",
        ),
        CardDesign(
            id = "congratulations",
            occasion = CardOccasion.Congratulations,
            titleAr = "مبروك",
            lineAr = "بالتوفيق دائمًا.",
        ),
    )

    fun byId(id: String?): CardDesign? = all.firstOrNull { it.id == id }

    fun of(occasion: CardOccasion): List<CardDesign> = all.filter { it.occasion == occasion }
}

/** What a card may say, and what it turns into when it is sent. */
object CardComposer {

    /** The server cuts a message body at 4000 characters; a card is far shorter than that. */
    const val MAX_LINE = 300

    sealed interface Verdict {
        data object Ok : Verdict
        data class Problem(val messageAr: String) : Verdict
    }

    /** True when the card can be sent as it stands. */
    fun check(designId: String?, line: String): Verdict {
        CardCatalogue.byId(designId) ?: return Verdict.Problem("اختر بطاقة أولًا.")
        if (line.length > MAX_LINE) {
            return Verdict.Problem("الرسالة أطول من " + ExtrasBNumbers.digits(MAX_LINE) + " حرف.")
        }
        return Verdict.Ok
    }

    /**
     * The text that travels with the card.
     *
     * It opens with the card's own name so the message reads as a card even in a client that does
     * not draw one, and it falls back to the design's printed line when the sender wrote nothing.
     */
    fun body(design: CardDesign, line: String): String {
        val head = "بطاقة تهنئة: " + design.titleAr
        val written = line.trim()
        return if (written.isEmpty()) head + "\n" + design.lineAr else head + "\n" + written
    }
}

/** A friend the card can go to. The id is the server's; the name is what the row draws. */
data class CardFriend(val userId: String, val nameAr: String)

/** Everything the greeting-cards screen draws. */
data class CardsState(
    val loading: Boolean = true,
    val friends: List<CardFriend> = emptyList(),
    val friendsErrorAr: String? = null,
    val selectedUserId: String? = null,
    val occasion: CardOccasion = CardOccasion.Ramadan,
    val designId: String? = null,
    val line: String = "",
    val sending: Boolean = false,
    val sentToAr: String? = null,
    val errorAr: String? = null,
) {
    /** The designs on the chosen occasion. */
    val designs: List<CardDesign> get() = CardCatalogue.of(occasion)

    val selectedFriend: CardFriend? get() = friends.firstOrNull { it.userId == selectedUserId }

    /** The card cannot be sent without a recipient, a design and a line the server will take. */
    val canSend: Boolean
        get() = !sending &&
            selectedUserId != null &&
            CardComposer.check(designId, line) is CardComposer.Verdict.Ok

    val emptyAr: String? get() = if (!loading && friendsErrorAr == null && friends.isEmpty()) "لا أصدقاء بعد. أضف صديقًا ثم ابعث له بطاقة." else null
}

sealed interface CardSendOutcome {
    data object Sent : CardSendOutcome
    data class Failed(val messageAr: String) : CardSendOutcome
}

/**
 * The card calls, in the order the screen needs them: who can receive, then send.
 *
 * It holds no Android type, so a plain JVM test drives it against the in-memory backend for
 * friends and chat and the in-memory extras for the card itself. The recipient is a user id; the
 * conversation is resolved by the server through `directConversation`, which is idempotent, so a
 * second card to the same person lands in the same thread.
 */
class CardsController(
    private val friends: FriendsApi,
    private val chat: ChatApi,
    private val extras: ExtrasBApi = ExtrasBDeps.api(),
    private val newClientId: () -> String = { UUID.randomUUID().toString() },
) {

    suspend fun load(previous: CardsState = CardsState()): CardsState {
        val result = friends.friends()
        return when (result) {
            is DataResult.Success -> previous.copy(
                loading = false,
                friends = result.value.items.map { CardFriend(it.id, it.displayName.ifBlank { "صديق" }) },
                friendsErrorAr = null,
            )
            is DataResult.Failure -> previous.copy(
                loading = false,
                friendsErrorAr = ExtrasBErrorCopy.of(result.error),
            )
        }
    }

    /**
     * Sends one card to [userId]. The recipient is resolved to a conversation first, so a failure
     * to open the thread is reported as itself and no card is sent into nothing.
     */
    suspend fun send(userId: String, designId: String?, line: String): CardSendOutcome {
        val design = CardCatalogue.byId(designId)
            ?: return CardSendOutcome.Failed("اختر بطاقة أولًا.")
        when (val verdict = CardComposer.check(designId, line)) {
            is CardComposer.Verdict.Problem -> return CardSendOutcome.Failed(verdict.messageAr)
            CardComposer.Verdict.Ok -> Unit
        }
        if (userId.isBlank()) return CardSendOutcome.Failed("اختر من ترسل إليه.")

        val conversation = when (val opened = chat.directConversation(userId)) {
            is DataResult.Success -> opened.value
            is DataResult.Failure -> return CardSendOutcome.Failed(ExtrasBErrorCopy.of(opened.error))
        }
        return when (
            val sent = extras.sendCard(
                conversationId = conversation.id,
                clientId = newClientId(),
                designId = design.id,
                titleAr = design.titleAr,
                body = CardComposer.body(design, line),
            )
        ) {
            is DataResult.Success -> CardSendOutcome.Sent
            is DataResult.Failure -> CardSendOutcome.Failed(ExtrasBErrorCopy.of(sent.error))
        }
    }
}
