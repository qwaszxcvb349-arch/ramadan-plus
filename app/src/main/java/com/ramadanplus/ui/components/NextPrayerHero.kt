package com.ramadanplus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.CreamSurface
import com.ramadanplus.core.design.GoldBright
import com.ramadanplus.core.design.NavySurface
import com.ramadanplus.core.design.Space
import com.ramadanplus.core.design.TypeScale
import com.ramadanplus.core.design.asTextStyle

/**
 * The one raised object the approved design gives each screen: the next prayer on navy.
 *
 * Home and the timetable both draw it, so it lives in one place - two copies would drift, and the
 * whole point of tonight's prayer work is that the card and the timetable cannot disagree. The
 * callers hand it text they already resolved from the same anchor; this only draws.
 *
 * [nameAr] and [timeAr] are the loud pair: the prayer's name at the 40/700 slot in cream and its time
 * at 56/700 in bright gold. [lineAr] is the countdown, [secondaryAr] the iqama line when there is one,
 * and [noteAr] an optional small line under both.
 */
@Composable
fun NextPrayerHero(
    nameAr: String,
    timeAr: String,
    lineAr: String?,
    modifier: Modifier = Modifier,
    secondaryAr: String? = null,
    noteAr: String? = null,
    tag: String = "next_prayer_hero",
    clockTag: String = "next_prayer_clock",
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(NavySurface, RoundedCornerShape(20.dp))
            .padding(horizontal = Space.l, vertical = Space.xl)
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(
            text = "الصلاة القادمة",
            style = MaterialTheme.typography.labelMedium,
            color = CreamSurface.copy(alpha = 0.72f),
        )
        Text(
            text = nameAr,
            style = TypeScale.heroName.asTextStyle(),
            color = CreamSurface,
        )
        Text(
            text = timeAr,
            style = TypeScale.heroNumeral.asTextStyle(),
            color = GoldBright,
            modifier = Modifier.testTag(clockTag),
        )
        if (lineAr != null) {
            Text(
                text = lineAr,
                style = MaterialTheme.typography.bodyMedium,
                color = CreamSurface.copy(alpha = 0.86f),
            )
        }
        if (secondaryAr != null) {
            Text(
                text = secondaryAr,
                style = MaterialTheme.typography.bodyMedium,
                color = CreamSurface.copy(alpha = 0.7f),
            )
        }
        if (noteAr != null) {
            Text(
                text = noteAr,
                style = MaterialTheme.typography.labelMedium,
                color = CreamSurface.copy(alpha = 0.6f),
            )
        }
    }
}
