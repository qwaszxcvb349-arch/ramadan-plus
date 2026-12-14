package com.ramadanplus.ui.chat.theme

/**
 * §14 (X) — the customisation layer: the theme, the accent and the bubble's silhouette.
 *
 * This file is the model. It holds no drawing and no storage: [ChatContrast] computes whether a
 * combination is legible, [ChatCustomisationStore] keeps it on the device, and
 * `ChatAppearanceSheet` draws the picker.
 *
 * §14's governing rule is copied here because every value in this package answers to it: no
 * customisation may break a matching row. The time and the tick have to stay readable, and a bubble
 * has to keep enough contrast with its own text. X4 is that rule made mechanical: a theme or a shape
 * whose contrast is weak is not offered at all, instead of being offered with a warning.
 */

/** §14 X2: the three silhouettes. Only the radius and the tail change; colours and padding do not. */
enum class ChatBubbleStyle(val id: String) {
    /** §3's own bubble: a 15dp radius on three corners, one squared, and the 9x13 tail. */
    WHATSAPP("whatsapp"),

    /** X2: «مدوّر» — 18 and a rounded tail. */
    ROUND("round"),

    /** X2: «مربع» — 4 and no tail. */
    SQUARE("square"),

    /**
     * The messaging spec's §1.3 silhouette: no tail at all, and the shape comes from one squared
     * corner on the sender's spine (4) against 18 everywhere else. It is a choice rather than the
     * default, because the default is the WhatsApp bubble Ahmed's reference shows.
     */
    LEDGER("ledger"),
    ;

    companion object {
        fun byId(id: String?): ChatBubbleStyle = entries.firstOrNull { it.id == id } ?: WHATSAPP
    }
}

/**
 * Everything the picker chooses, in one value.
 *
 * [followSystem] is the switch and [night] is the explicit choice under it, rather than one
 * three-valued field: the switch is what the sheet draws, and a person who turns "follow the
 * system" off expects the last theme they picked to still be there instead of being reset to night.
 *
 * The default is the app as it is today - the phone's own setting, the green the marks already use,
 * and §3's bubble - so nothing on screen moves until someone chooses something.
 */
data class ChatCustomisation(
    val followSystem: Boolean = true,
    val night: Boolean = false,
    val accent: ChatAccent = ChatAccent.Default,
    val bubble: ChatBubbleStyle = ChatBubbleStyle.WHATSAPP,
    /** §1.2's four message themes. Global; a per-chat override is the next step and lives elsewhere. */
    val theme: ChatMessageTheme = ChatMessageTheme.Default,
) {
    /** The theme this draws in, given what the phone reports. */
    fun isNight(systemNight: Boolean): Boolean = if (followSystem) systemNight else night

    companion object {
        val Default = ChatCustomisation()
    }
}
