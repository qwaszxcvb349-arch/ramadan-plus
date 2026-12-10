package com.ramadanplus.core.design

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/**
 * The pieces every screen was rebuilding by hand: a card, a screen heading, a gold section
 * heading, a hairline.
 *
 * Each one is the code the approved screens already run, written once. Nothing new is drawn here.
 * A card that needs a tap takes `Modifier.clickable` from the caller, which is how the Quran
 * screens do it, so the card keeps Material's own click feedback out of the way.
 */

/** A surface-coloured card with the 16.dp inset the screens use, and a column inside it. */
@Composable
fun RamadanCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Space.card),
            content = content,
        )
    }
}

/**
 * The title a screen opens with, and the line under it that says what the screen is for.
 * The pair is what the Quran mode chooser and every reader header show.
 */
@Composable
fun ScreenHeading(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs),
            )
        }
    }
}

/**
 * A heading inside a screen or a card, in the theme's gold: the card headings in About, the
 * "continue reading" title on the khatma screen, and the country headers in the reciter picker.
 *
 * Those three are the same colour and differ only in size, so [style] picks the step:
 * `titleMedium` for a heading in a card, `labelLarge` for a group label in a list.
 */
@Composable
fun SectionHeading(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
) {
    Text(
        text = text,
        style = style,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier,
    )
}

/** The one-pixel rule the lists use between rows. */
@Composable
fun HairlineRule(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outline,
) {
    HorizontalDivider(modifier = modifier, thickness = Space.hairline, color = color)
}
