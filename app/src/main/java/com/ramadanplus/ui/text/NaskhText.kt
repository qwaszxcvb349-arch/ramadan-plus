package com.ramadanplus.ui.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily

/**
 * The Naskh face, for the places the design sets in Naskh: the Quran, a duaa, and a prayer's name.
 * Everything else stays on the system sans, which is what makes the split read as a choice.
 *
 * Amiri Regular, by the Amiri Project Authors, under the SIL Open Font License 1.1. The licence
 * travels with the font in the APK: `assets/fonts/Amiri-OFL.txt`. It is loaded from assets the same
 * way the mushaf's Uthmanic face is, so both live beside each other and neither needs the R class.
 *
 * The family is remembered per context so the face is parsed once for the screen that draws it.
 */
@Composable
fun naskhFamily(): FontFamily {
    val context = LocalContext.current
    return remember(context) {
        FontFamily(Font("fonts/Amiri-Regular.ttf", context.assets))
    }
}
