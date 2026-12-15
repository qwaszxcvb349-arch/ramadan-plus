package com.ramadanplus.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.Space
import com.ramadanplus.core.design.theme.AccentDecision
import com.ramadanplus.core.design.theme.AccentMath
import com.ramadanplus.core.design.theme.AccentPicker
import com.ramadanplus.core.design.theme.Palettes
import com.ramadanplus.core.design.theme.ThemeChoice
import com.ramadanplus.ui.nav.AppMode
import java.util.Locale

/**
 * The theme picker: a palette, and any accent the person wants on top of it.
 *
 * The rule it draws is the one Ahmed approved: the palette is the app's surfaces and stays as it is,
 * the accent is free, and a colour that cannot be read on the current paper is refused at the moment
 * of picking - with the reason in one line and the nearest passing shade offered in its place. The
 * numbers come from [AccentPicker]; this file only draws them, so the rule cannot drift from the test
 * that pins it.
 *
 * It writes through [ThemeChoiceMemory], so the app redraws behind the sheet as the choice changes
 * rather than after a restart.
 */
@Composable
fun ThemePickerSheet(
    half: AppMode,
    dark: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val stored = ThemeChoiceMemory.of(context, half).value
    var paletteId by remember { mutableStateOf(stored.paletteId) }
    var hue by remember { mutableStateOf(stored.accentHue ?: DEFAULT_HUE) }

    val preset = Palettes.byId(paletteId) ?: Palettes.default
    val paper = preset.tokens(dark).background
    val decision = remember(hue, paletteId, dark) { AccentPicker.decide(hue, paper) }

    fun commit(nextHue: Double?) {
        ThemeChoiceMemory.write(context, half, ThemeChoice(paletteId, nextHue))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
            .padding(Space.s)
            .testTag("theme_picker_sheet"),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "المظهر",
                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("theme_picker_done")) {
                Text("تمام", color = MaterialTheme.colorScheme.primary)
            }
        }

        // ---- the palette: the surfaces, which are the app's identity ----
        Text(
            text = "البالِت",
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.xxs),
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            Palettes.all.forEach { candidate ->
                val tokens = candidate.tokens(dark)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            paletteId = candidate.id
                            // The hue is kept only if it still passes on the new paper; otherwise the
                            // palette's own accent is used and the sheet says so on the next line.
                            commit(hue.takeIf { AccentMath.accentFor(it, tokens.background) != null })
                        }
                        .testTag("theme_palette_" + candidate.id),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 56.dp, height = 40.dp)
                            .background(Color(tokens.background), RoundedCornerShape(10.dp))
                            .then(
                                if (candidate.id == paletteId) {
                                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                                } else {
                                    Modifier
                                },
                            ),
                    )
                    Text(
                        text = candidate.nameAr,
                        style = TextStyle(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        // ---- the accent: free, and checked against the paper as it moves ----
        Text(
            text = "لون الأكسنت",
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs),
        )
        Slider(
            value = hue.toFloat(),
            onValueChange = { value ->
                hue = value.toDouble()
                commit(hue.takeIf { AccentMath.accentFor(it, paper) != null })
            },
            valueRange = 0f..359f,
            modifier = Modifier.fillMaxWidth().testTag("theme_accent_slider"),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            val shown = when (decision) {
                is AccentDecision.Accepted -> Color(decision.argb)
                is AccentDecision.Refused -> decision.nearest?.let { Color(it) } ?: Color(paper)
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(shown, CircleShape)
                    .testTag("theme_accent_swatch"),
            )
            Text(
                text = readout(decision),
                style = TextStyle(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).testTag("theme_accent_readout"),
            )
        }
        // What the slider actually chooses, said plainly. A hue is not a colour: the app picks the
        // lightness that keeps the text readable, and a person who moves the slider should know that
        // the shade they see is the app's choice rather than a bug in their pick. Measured on
        // 15 December: on both of the app's papers every one of the 360 hues can be made to pass, so
        // the refusal below is a safety net that does not fire in practice - this line is what tells
        // the truth about that.
        Text(
            text = "بتختار الدرجة، والتطبيق بيظبط الإضاءة عشان الكتابة تتقرا على الورق الحالي.",
            style = TextStyle(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("theme_accent_hint"),
        )

        // ---- the refusal: the reason in one line, and the shade that would work ----
        (decision as? AccentDecision.Refused)?.let { refused ->
            Text(
                text = "اللون ده ما بيتقراش على الورق الحالي: التباين " + ratio(refused.ratio) +
                    " والمطلوب " + ratio(AccentMath.TEXT_FLOOR) + ".",
                style = TextStyle(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("theme_accent_refusal"),
            )
            refused.nearest?.let { nearest ->
                TextButton(
                    onClick = {
                        val nearestHue = refused.nearestHue ?: hue
                        hue = nearestHue
                        commit(nearestHue)
                    },
                    modifier = Modifier.testTag("theme_accent_nearest"),
                ) {
                    Text(
                        text = "استخدم أقرب درجة بتعدّي (" + ratio(refused.nearestRatio ?: 0.0) + ")",
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Text(
            text = "التخصيص على الجهاز بس، ومش بيتزامن بين الأجهزة.",
            style = TextStyle(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xxs),
        )
    }
}

/** The hue the slider starts at when nothing has been chosen: the app's own gold. */
private const val DEFAULT_HUE = 85.0

/** The live line: what the accent scores right now, or what the offered shade scores. */
private fun readout(decision: AccentDecision): String = when (decision) {
    is AccentDecision.Accepted -> "التباين " + ratio(decision.ratio) + " - بيعدّي"
    is AccentDecision.Refused -> decision.nearestRatio?.let { "أقرب درجة: " + ratio(it) }
        ?: "مفيش درجة على الورق ده بتعدّي"
}

/** A ratio as it is written in Arabic: one decimal, Arabic-Indic digits, the Arabic separator. */
private fun ratio(value: Double): String {
    val formatted = String.format(Locale.US, "%.1f", value)
    val arabic = formatted.map { character ->
        when (character) {
            in '0'..'9' -> ('\u0660' + (character - '0'))
            '.' -> '\u066B'
            else -> character
        }
    }.joinToString("")
    return "$arabic:١"
}
