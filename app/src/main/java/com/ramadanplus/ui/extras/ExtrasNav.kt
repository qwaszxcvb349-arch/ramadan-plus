package com.ramadanplus.ui.extras

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.ramadanplus.ui.extras.notes.QuranNotesScreen
import com.ramadanplus.ui.extras.organiser.RamadanOrganiserScreen
import com.ramadanplus.ui.extras.radio.QuranRadioScreen
import com.ramadanplus.ui.extras.status.FriendStatusesScreen
import com.ramadanplus.ui.extras.surprise.DailySurpriseScreen
import com.ramadanplus.ui.extras.voice.VoiceSearchScreen

/**
 * The six Phase 13 extras, registered in one call.
 *
 * This is the whole integration: inside the shell's `NavHost`, one line -
 *
 * ```
 * extrasGraph(onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } })
 * ```
 *
 * - and one entry point that sends `ExtrasRoutes.Hub` to the same `navigate`. Nothing in
 * `ui/nav/Routes.kt`, `Screens.kt` or the NavHost's own routes has to change, which is what
 * `docs/NAVIGATION_CONTRACT.md` asks of a stream that is not the build stream.
 */
fun NavGraphBuilder.extrasGraph(onNavigate: (String) -> Unit, onBack: () -> Unit = {}) {
    composable(ExtrasRoutes.Hub) { ExtrasHubScreen(onOpen = onNavigate, onBack = onBack) }
    composable(ExtrasRoutes.Radio) { QuranRadioScreen(onBack = onBack) }
    composable(ExtrasRoutes.Notes) { QuranNotesScreen(onBack = onBack) }
    composable(ExtrasRoutes.Organiser) { RamadanOrganiserScreen() }
    composable(ExtrasRoutes.Surprise) { DailySurpriseScreen(onBack = onBack) }
    composable(ExtrasRoutes.Statuses) { FriendStatusesScreen() }
    composable(ExtrasRoutes.Voice) { VoiceSearchScreen(onBack = onBack) }
}
