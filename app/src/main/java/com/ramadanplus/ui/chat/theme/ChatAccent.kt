package com.ramadanplus.ui.chat.theme

import androidx.compose.ui.graphics.Color

/**
 * §14 X1: the accent, which colours the live marks - the send circle, the active tab, the unread
 * badge, the play dot and the mic badge on a voice row - and nothing a person reads.
 *
 * The default is `#25D366`, the colour those marks are drawn in today, so the default theme does not
 * move. [presets] are the five accents §14 X4 computes a bubble for; anything else is a hue off the
 * sheet's ramp, which is what "a custom accent" means here.
 *
 * The stored form is `id|argb` so an accent added later can be read back by an older build as the
 * default instead of as a wrong colour.
 */
data class ChatAccent(val argb: Long, val id: String) {

    val color: Color get() = Color(argb)

    /**
     * §14: the default accent is not part of the derivation - with it the bubble stays exactly the
     * one WhatsApp draws (`#005C4B` at night, `#D9FDD3` by day). The derivation starts at the first
     * accent somebody actually chooses.
     */
    val isDefault: Boolean get() = id == GREEN

    /** The ramp position, when this accent came off the hue ramp. */
    val hue: Int?
        get() = if (id.startsWith(HUE_PREFIX)) id.removePrefix(HUE_PREFIX).toIntOrNull() else null

    fun encode(): String = id + SEPARATOR + argb.toString(16)

    companion object {
        const val GREEN = "green"
        const val BLUE = "blue"
        const val PURPLE = "purple"
        const val GOLD = "gold"
        const val RED = "red"

        private const val HUE_PREFIX = "hue_"
        private const val SEPARATOR = "|"

        /** X1: the marks' own green, so choosing nothing changes nothing. */
        val Default = ChatAccent(0xFF25D366, GREEN)

        /** X4's five, in the doc's order. Their derived bubbles are in [ChatContrast]. */
        val presets: List<ChatAccent> = listOf(
            Default,
            ChatAccent(0xFF53BDEB, BLUE),
            ChatAccent(0xFF7C6BE8, PURPLE),
            ChatAccent(0xFFE3B767, GOLD),
            ChatAccent(0xFFF15C6D, RED),
        )

        /** The ramp's step: 30 degrees, so twelve stops and no two of them look alike. */
        const val HUE_STEP = 30

        /**
         * A hue off the ramp. Saturation and value are the average of the five presets, so a custom
         * accent has the same weight on screen as the ones the doc computed; only the hue is the
         * person's.
         */
        private const val CUSTOM_SATURATION = 0.65
        private const val CUSTOM_VALUE = 0.90

        fun ofHue(degrees: Int): ChatAccent {
            val hue = ((degrees % 360) + 360) % 360
            val argb = ChatContrast.argbOf(hue.toDouble(), CUSTOM_SATURATION, CUSTOM_VALUE)
            return ChatAccent(argb, HUE_PREFIX + hue)
        }

        /** Every stop on the ramp, in order, for the sheet's draggable row. */
        fun hueRamp(): List<ChatAccent> = (0 until 360 step HUE_STEP).map { ofHue(it) }

        /** Reads the stored form. Anything unreadable is the default, never a made-up colour. */
        fun parse(stored: String?): ChatAccent {
            if (stored.isNullOrBlank()) return Default
            val id = stored.substringBefore(SEPARATOR)
            val argb = stored.substringAfter(SEPARATOR, "").toLongOrNull(16) ?: return Default
            if ((argb and 0xFF000000L) != 0xFF000000L) return Default
            if (argb > 0xFFFFFFFFL) return Default
            presets.firstOrNull { it.id == id }?.let { return it }
            if (id.startsWith(HUE_PREFIX)) {
                val degrees = id.removePrefix(HUE_PREFIX).toIntOrNull() ?: return Default
                return ofHue(degrees)
            }
            return Default
        }
    }
}
