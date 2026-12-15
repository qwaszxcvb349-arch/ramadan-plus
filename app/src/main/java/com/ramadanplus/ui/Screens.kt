package com.ramadanplus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.ramadanplus.ui.account.IdentityCache
import com.ramadanplus.ui.nav.AppDeps
import androidx.compose.ui.platform.testTag
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.calendar.RamadanCalendarScreen
import com.ramadanplus.ui.about.AboutPage
import com.ramadanplus.ui.about.AboutScreen
import com.ramadanplus.ui.about.AccountScreenContent
import com.ramadanplus.ui.adhkar.AdhkarScreen
import com.ramadanplus.ui.adhkar.AdhkarLibraryScreen
import com.ramadanplus.ui.adhkar.AdhkarLibrarySection
import com.ramadanplus.ui.deeds.DeedsScreen
import com.ramadanplus.ui.worship.PrayerTimesScreen
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The screens the navigation shell opens. Each top-level destination has its own composable here,
 * and each one is the real screen: the home glance, the prayer times, the worship loop. A tab that
 * has nothing real behind it yet is not drawn as an empty control.
 */

/**
 * The three screens the worship tab holds: the timetable, the adhkar that belong with it, and the
 * Hijri calendar with the zakat al-fitr sum.
 */
enum class WorshipPage(val labelAr: String, val tag: String) {
    Prayer("مواقيت الصلاة", "worship_prayer"),
    Adhkar("الأذكار", "worship_adhkar"),
    Duas("أدعية رمضان", "worship_duas"),
    Hadith("أحاديث موثقة", "worship_hadith"),
    Tasbih("السبحة", "worship_tasbih"),
    Favorites("المفضلة", "worship_favorites"),
    Calendar("التقويم والزكاة", "worship_calendar"),
    ;

    companion object {
        /**
         * The pages the adhkar screen offers as cards beside its own three sets.
         *
         * The timetable is not here: it is where the tab opens, and a card back to the screen you
         * came from is not a destination. The adhkar sets are not here either - they have their own
         * cards with their own counts.
         */
        val libraryEntries: List<WorshipPage> = listOf(Duas, Hadith, Tasbih, Favorites, Calendar)
    }
}

/**
 * The worship tab: prayer times first, because that is what the adhan notification opens, with the
 * adhkar one tap away on the same tab. The switch sits above both screens rather than inside
 * either, so neither screen has to know the other exists.
 */
@Composable
fun WorshipScreen() {
    var page by remember { mutableStateOf(WorshipPage.Prayer) }
    Column(modifier = Modifier.fillMaxSize()) {
        // No chip strip anywhere. The approved frame draws none, so the library is reached the way
        // the timetable points at it and every library page gets back to it the same way: one quiet
        // line, not a scroller across the top of the screen.
        if (page != WorshipPage.Prayer && page != WorshipPage.Adhkar) {
            TextButton(
                onClick = { page = WorshipPage.Adhkar },
                modifier = Modifier
                    .padding(start = Space.screen, end = Space.screen, top = Space.sm)
                    .testTag("worship_back_to_sections"),
            ) {
                Text("‹ الأقسام")
            }
        }
        when (page) {
            WorshipPage.Prayer -> PrayerTimesScreen(onOpenAdhkar = { page = WorshipPage.Adhkar })
            WorshipPage.Adhkar -> AdhkarScreen(
                onOpenPage = { chosen -> page = chosen },
                onBackToTimes = { page = WorshipPage.Prayer },
            )
            WorshipPage.Duas -> AdhkarLibraryScreen(AdhkarLibrarySection.Duas)
            WorshipPage.Hadith -> AdhkarLibraryScreen(AdhkarLibrarySection.Hadith)
            WorshipPage.Tasbih -> AdhkarLibraryScreen(AdhkarLibrarySection.Tasbih)
            WorshipPage.Favorites -> AdhkarLibraryScreen(AdhkarLibrarySection.Favorites)
            WorshipPage.Calendar -> RamadanCalendarScreen()
        }
    }
}

/**
 * One library page as a card in the sections grid.
 *
 * The colours are the ones the approved frame uses for its category cards, and the mark is drawn
 * rather than pulled from an icon set that has no bead, page or calendar glyph.
 */
@Composable
internal fun WorshipPageCard(page: WorshipPage, onOpen: () -> Unit) {
    val ground = when (page) {
        WorshipPage.Duas -> Color(0xFF5B4557)
        WorshipPage.Hadith -> Color(0xFF3E4E6B)
        WorshipPage.Tasbih -> Color(0xFF3A3F58)
        WorshipPage.Favorites -> Color(0xFF6B5A3E)
        WorshipPage.Calendar -> Color(0xFF3F5E57)
        else -> Color(0xFF46586B)
    }
    val ink = Color(0xFFF7F3EA)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(ground)
            .clickable(onClick = onOpen)
            .semantics { contentDescription = page.labelAr }
            .testTag("worship_card_${page.tag}")
            .padding(Space.card),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PageMark(page = page, ink = ink)
        }
        Text(
            text = page.labelAr,
            style = MaterialTheme.typography.titleMedium,
            color = ink,
            modifier = Modifier.padding(top = Space.xl),
        )
    }
}

@Composable
private fun PageMark(page: WorshipPage, ink: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        when (page) {
            // A page of text: two rules.
            WorshipPage.Hadith -> {
                drawLine(ink, Offset(w * 0.12f, h * 0.36f), Offset(w * 0.88f, h * 0.36f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                drawLine(ink, Offset(w * 0.12f, h * 0.64f), Offset(w * 0.68f, h * 0.64f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
            }
            // Beads on a string.
            WorshipPage.Tasbih -> {
                listOf(0.18f, 0.5f, 0.82f).forEach { x ->
                    drawCircle(ink, radius = w * 0.11f, center = Offset(w * x, h * 0.5f))
                }
            }
            // A star, the same shape the bar uses for the favourites.
            WorshipPage.Favorites -> {
                val star = Path().apply {
                    val cx = w / 2f
                    val cy = h / 2f
                    val outer = w * 0.46f
                    val inner = outer * 0.44f
                    for (point in 0 until 10) {
                        val radius = if (point % 2 == 0) outer else inner
                        val angle = Math.toRadians(-90.0 + point * 36.0)
                        val x = cx + (radius * Math.cos(angle)).toFloat()
                        val y = cy + (radius * Math.sin(angle)).toFloat()
                        if (point == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(star, ink)
            }
            // A month: four days of it.
            WorshipPage.Calendar -> {
                listOf(0.3f, 0.7f).forEach { y ->
                    listOf(0.3f, 0.7f).forEach { x ->
                        drawCircle(ink, radius = w * 0.11f, center = Offset(w * x, h * y))
                    }
                }
            }
            // A supplication: a droplet, the shape Arabic uses for a tear at the end of a dua.
            else -> {
                val drop = Path().apply {
                    moveTo(w * 0.5f, h * 0.10f)
                    cubicTo(w * 0.78f, h * 0.42f, w * 0.86f, h * 0.62f, w * 0.5f, h * 0.90f)
                    cubicTo(w * 0.14f, h * 0.62f, w * 0.22f, h * 0.42f, w * 0.5f, h * 0.10f)
                    close()
                }
                drawPath(drop, ink)
            }
        }
    }
}

/**
 * The challenges tab opens on the worship loop: the day's deed, the Fajr record with its run and
 * badges, and the points those earn. Group challenges are still to come and are not drawn.
 */
@Composable
fun ChallengesScreen() = DeedsScreen()

/**
 * The account tab. The profile half is still the shell; the credits, privacy and terms pages are
 * real and reachable from here, because the recitation sources require credit now, not later.
 */
@Composable
fun AccountScreen(
    onOpenAssistant: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenGifts: () -> Unit,
    onOpenExtras: () -> Unit,
    onOpenIdentity: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenCards: () -> Unit,
    onOpenFamily: () -> Unit,
    onOpenWird: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenEmailAccount: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenOnboarding: () -> Unit = {},
    onSignOut: (allDevices: Boolean) -> Unit = {},
) {
    var page by remember { mutableStateOf<AboutPage?>(null) }
    // The look, as a sheet over this tab: it changes what is behind it, so it is not a page to go to
    // and come back from.
    var themeOpen by remember { mutableStateOf(false) }
    // Read on every composition rather than remembered: signing out and back in happens on this tab,
    // and a remembered answer would keep drawing a row for an account that has already ended.
    val context = LocalContext.current
    val signedInAsEmail = signedInAsEmailAccount(
        accountType = IdentityCache(context).read()?.accountType,
        signedIn = AppDeps.session(context).signedIn(),
    )
    val open = page
    if (open != null) {
        AboutScreen(page = open, onBack = { page = null })
        return
    }
    AccountScreenContent(
        onOpenTheme = { themeOpen = true },
        onOpenPage = { page = it },
        onOpenAssistant = onOpenAssistant,
        onOpenFriends = onOpenFriends,
        onOpenGroups = onOpenGroups,
        onOpenChat = onOpenChat,
        onOpenGifts = onOpenGifts,
        onOpenExtras = onOpenExtras,
        onOpenIdentity = onOpenIdentity,
        onOpenPrivacy = onOpenPrivacy,
        onOpenCards = onOpenCards,
        onOpenFamily = onOpenFamily,
        onOpenWird = onOpenWird,
        onOpenRewards = onOpenRewards,
        onOpenEmailAccount = onOpenEmailAccount,
        onOpenBackup = onOpenBackup,
        onOpenOnboarding = onOpenOnboarding,
        signedInAsEmail = signedInAsEmail,
        onSignOut = onSignOut,
    )

    if (themeOpen) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { themeOpen = false }
                    .testTag("theme_picker_scrim"),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(Space.s),
            ) {
                com.ramadanplus.ui.theme.ThemePickerSheet(
                    half = com.ramadanplus.ui.nav.AppModeStore.read(context),
                    dark = androidx.compose.foundation.isSystemInDarkTheme(),
                    onDismiss = { themeOpen = false },
                )
            }
        }
    }
}

/**
 * Whether the account tab offers a sign-out.
 *
 * Only an account with a password has something to sign out of. A guest account is the app's default
 * and has nothing to come back to, so ending it would leave the phone with no session and no way
 * back in - which reads as a bug, not as a feature.
 */
internal fun signedInAsEmailAccount(accountType: String?, signedIn: Boolean): Boolean =
    signedIn && accountType == "email"
