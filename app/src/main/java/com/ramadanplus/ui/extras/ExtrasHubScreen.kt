package com.ramadanplus.ui.extras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.clickable
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space

/** One row of the hub. [route] is what the registration navigates to. */
data class ExtrasEntry(
    val route: String,
    val titleAr: String,
    val detailAr: String,
)

/**
 * The six Phase 13 extras, on one screen.
 *
 * A hub rather than six rows scattered through the app: none of them belongs to a tab the app
 * already has (the radio is not the reader, the organiser is not the prayer timetable), and six
 * new rows on the account tab would have pushed the existing ones off the screen.
 */
@Composable
fun ExtrasHubScreen(onOpen: (String) -> Unit,
    onBack: () -> Unit = {},
) {
    val entries = listOf(
        ExtrasEntry(
            route = ExtrasRoutes.Radio,
            titleAr = "إذاعة القرآن",
            detailAr = "تسع إذاعات لتلاوات متصلة، تعمل والتطبيق في الخلفية",
        ),
        ExtrasEntry(
            route = ExtrasRoutes.Notes,
            titleAr = "ملاحظات قرآنية",
            detailAr = "ملاحظتك على الآية، محفوظة على جهازك مع نص الآية",
        ),
        ExtrasEntry(
            route = ExtrasRoutes.Organiser,
            titleAr = "منظم رمضان",
            detailAr = "سبعة أعمال لليوم، مع وقت السحور والإفطار وعدّ الأيام المتصلة",
        ),
        ExtrasEntry(
            route = ExtrasRoutes.Surprise,
            titleAr = "مفاجأة اليوم",
            detailAr = "آية واحدة كل يوم، من نص المصحف الذي في التطبيق",
        ),
        ExtrasEntry(
            route = ExtrasRoutes.Statuses,
            titleAr = "حالات الأصدقاء",
            detailAr = "حالتك التي يراها أصدقاؤك، وحالاتهم",
        ),
        ExtrasEntry(
            route = ExtrasRoutes.Voice,
            titleAr = "البحث الصوتي",
            detailAr = "قل اسم سورة أو كلمة من آية، ويُبحث في نص المصحف",
        ),
    )

    Column(modifier = Modifier.fillMaxSize().testTag("extras_hub")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Space.screen, end = Space.screen, top = Space.stack),
        ) {
            // A screen reached from a list must not depend on the system back button: a device
            // with the gesture bar hidden leaves it with no way out.
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag("extras_hub_back"),
            ) { Text("رجوع") }

            ScreenHeading(
                title = "المزيد",
                subtitle = "ستة من مميزات رمضان الإضافية",
            )
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = Space.screen,
                end = Space.screen,
                top = Space.stack,
                bottom = Space.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            items(entries, key = { it.route }) { entry ->
                RamadanCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("extras_row_${entry.route.replace('/', '_')}")
                        .clickable { onOpen(entry.route) },
                ) {
                    SectionHeading(text = entry.titleAr)
                    Text(
                        text = entry.detailAr,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xs),
                    )
                }
            }
        }
    }
}
