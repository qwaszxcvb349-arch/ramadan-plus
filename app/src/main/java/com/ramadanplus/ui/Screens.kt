package com.ramadanplus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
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
        // The chip scroller is gone from the timetable, because the approved screen has no strip
        // across the top and that strip is one of the things that read as messy. It stays on the
        // pages behind it, where it is the only way between them, and the timetable reaches them
        // through one quiet link at its end.
        if (page != WorshipPage.Prayer) {
            Row(
                // Scroll first, then pad: with the padding outside the scroll container the first
                // and last chips sit flush against the screen edge and read as clipped.
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = Space.screen, end = Space.screen, top = Space.sm),
                horizontalArrangement = Arrangement.spacedBy(Space.chip),
            ) {
                WorshipPage.entries.forEach { option ->
                    FilterChip(
                        modifier = Modifier.testTag(option.tag),
                        selected = option == page,
                        onClick = { page = option },
                        label = { Text(option.labelAr) },
                    )
                }
            }
        }
        when (page) {
            WorshipPage.Prayer -> PrayerTimesScreen(onOpenAdhkar = { page = WorshipPage.Adhkar })
            WorshipPage.Adhkar -> AdhkarScreen()
            WorshipPage.Duas -> AdhkarLibraryScreen(AdhkarLibrarySection.Duas)
            WorshipPage.Hadith -> AdhkarLibraryScreen(AdhkarLibrarySection.Hadith)
            WorshipPage.Tasbih -> AdhkarLibraryScreen(AdhkarLibrarySection.Tasbih)
            WorshipPage.Favorites -> AdhkarLibraryScreen(AdhkarLibrarySection.Favorites)
            WorshipPage.Calendar -> RamadanCalendarScreen()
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
    onOpenCards: () -> Unit,
    onOpenFamily: () -> Unit,
    onOpenWird: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenEmailAccount: () -> Unit,
    onOpenBackup: () -> Unit,
    onSignOut: () -> Unit = {},
) {
    var page by remember { mutableStateOf<AboutPage?>(null) }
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
        onOpenPage = { page = it },
        onOpenAssistant = onOpenAssistant,
        onOpenFriends = onOpenFriends,
        onOpenGroups = onOpenGroups,
        onOpenChat = onOpenChat,
        onOpenGifts = onOpenGifts,
        onOpenExtras = onOpenExtras,
        onOpenIdentity = onOpenIdentity,
        onOpenCards = onOpenCards,
        onOpenFamily = onOpenFamily,
        onOpenWird = onOpenWird,
        onOpenRewards = onOpenRewards,
        onOpenEmailAccount = onOpenEmailAccount,
        onOpenBackup = onOpenBackup,
        signedInAsEmail = signedInAsEmail,
        onSignOut = onSignOut,
    )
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
