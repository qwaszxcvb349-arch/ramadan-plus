package com.ramadanplus.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.ui.text.naskhFamily

/**
 * The day as one rule: the five prayers as dots, the current moment as a tick between them, and the
 * stretch already lived drawn in the accent colour.
 *
 * All the arithmetic lives in [PrayerDayRule]; this only places what that returns. The rule draws no
 * labels under its dots on purpose: five names along a phone's width collide at any real font size,
 * so the name and the time are carried by the large line under the rule, where they can be read.
 *
 * Colours come from the screen's palette, so the night ground will take the same drawing unchanged.
 */
@Composable
fun PrayerDayRuleView(
    rule: PrayerDayRule,
    accent: Color,
    ruleColor: Color,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().height(28.dp).testTag("home_day_rule"),
    ) {
        val width = maxWidth

        // The rule itself: a hairline across the whole day.
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(1.dp)
                .background(ruleColor),
        )

        // What has been lived: from the first prayer to now, in the accent colour.
        if (rule.elapsedFraction > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(rule.elapsedFraction + rule.slots.first().fraction)
                    .height(2.dp)
                    .background(accent)
                    .testTag("home_day_rule_elapsed"),
            )
        }

        // Each prayer as a dot at its own minute of the day.
        rule.slots.forEach { slot ->
            val passed = slot.minuteOfDay <= rule.nowMinute
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = width * slot.fraction - 3.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (passed) accent else ruleColor)
                    .testTag("home_day_rule_dot_${slot.name}"),
            )
        }

        // The moment the person is in, as a tick taller than the dots so it reads as "here".
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = width * rule.nowFraction - 1.dp)
                .size(width = 2.dp, height = 18.dp)
                .background(accent)
                .testTag("home_day_rule_now"),
        )
    }
}

/**
 * The next prayer as the one large number on the screen, with the iqama line under it.
 *
 * [iqamaAr] is drawn only when the app knows it; a missing iqama leaves the line out rather than
 * printing an empty one, because an empty line under a time reads as a time that failed to load.
 */
@Composable
fun NextPrayerLine(
    nameAr: String,
    timeAr: String,
    iqamaAr: String?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().testTag("home_next_prayer_line")) {
        Text(
            text = nameAr,
            // A prayer's name is set in Naskh, the rest of the app in the system sans: that split is
            // the design, and it is what makes the name read as a name rather than a label.
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = naskhFamily()),
            color = accent,
            modifier = Modifier.testTag("home_next_prayer_name"),
        )
        Text(
            text = timeAr,
            style = TextStyle(
                fontSize = 52.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 1.sp,
                fontFamily = naskhFamily(),
            ),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 2.dp).testTag("home_next_prayer_time"),
        )
        if (iqamaAr != null) {
            Text(
                text = iqamaAr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp).testTag("home_next_prayer_iqama"),
            )
        }
    }
}
