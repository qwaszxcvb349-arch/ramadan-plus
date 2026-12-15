package com.ramadanplus

import android.content.Intent
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import com.ramadanplus.selfheal.SelfHealReports
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.LayoutDirection
import com.ramadanplus.core.design.RamadanPlusTheme
import com.ramadanplus.prayer.AdhanScheduler
import com.ramadanplus.prayer.MealReminders
import com.ramadanplus.prayer.QadrReminders
import com.ramadanplus.prayer.Reminders
import com.ramadanplus.selfheal.SelfHealRuntime
import com.ramadanplus.ui.RamadanPlusApp
import com.ramadanplus.ui.chat.ChatRealtimeService

class MainActivity : ComponentActivity() {

    companion object {
        /** Set by the adhan notification so tapping it lands on the prayer times. */
        const val EXTRA_OPEN_WORSHIP = "openWorship"

        /** Set by a message notification so tapping it lands in that conversation. */
        const val EXTRA_OPEN_CONVERSATION = "openConversation"
    }

    // testTagsAsResourceId is still marked experimental, and it is the one thing that lets a check
    // name the control it touched instead of guessing at its text.
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // First, so a crash during the rest of startup is recorded rather than lost: the handler
        // writes the incident to disk before the process dies, and the repair runs on the next start.
        SelfHealRuntime.install(this)
        // The alarm chain is rebuilt every time the app starts: a missed alarm, a reboot or a
        // cleared data store would otherwise silence the adhan with nothing on screen to say so.
        AdhanScheduler.scheduleNext(this)
        // Same reason as the adhan: an alarm that was never set, or was lost to a reboot or a
        // cleared store, would leave the suhoor, imsak and iftar switches on and silent.
        MealReminders.scheduleAll(this)
        // And the reminders that are not meals - the adhkar, the wird, the fajr reminder and the
        // daily deed. They had defaults, a planner and a receiver, and nothing set their alarms.
        Reminders.scheduleAll(this)
        // And the odd nights of the last ten, which are dates rather than a daily habit.
        QadrReminders.scheduleAll(this)
        // The guest account, once per install, off the main thread and never in front of the UI: the
        // app works fully without it (prayer times, adhan, adhkar, deeds are all on the device), and
        // only the social screens need a session. A first launch with no connection must not put a
        // spinner or an error between him and the app, so nothing here waits for the answer.
        lifecycleScope.launch {
            runCatching { AppDeps.guestAccount(this@MainActivity).ensure() }
            // The guest account is a session like any other and can hold a socket, so the service
            // starts here for a first launch that had no tokens yet. Off the main thread, after the
            // first frame, which is what the five-second window needs.
            ChatRealtimeService.startIfSignedIn(this@MainActivity)
        }
        // From here on the app catches up by itself. The watcher is started once for the process
        // and survives this screen: when the connection comes back it retries the work that was
        // waiting offline, so a phone that first ran with no network gets its account the moment
        // there is one, without anyone opening a screen.
        runCatching { AppDeps.sync(this) }
        // RAMADAN CHAT receives while the app is not on screen: the connection lives in a small
        // foreground service, so a message that arrives with the app closed still reaches a
        // notification instead of waiting for the next time a screen is opened.
        //
        // It is not started here, and not blindly. Android gives a foreground service five seconds to
        // post its notification, and this service's onCreate shares the main thread with the app's
        // first composition: on the device run of 15 December that window ran out while the app was
        // drawing its first screen and the system killed the process (run 49484352225). So it starts
        // after the first frame, when the main thread is free, and only if there is a session to keep
        // alive - a guest with no account has no socket, and a service with no job is a liability.
        window.decorView.post { ChatRealtimeService.startIfSignedIn(this) }
        // The incidents this phone could not repair go to the server once per start, off the main
        // thread and silently: a phone with no connection is the normal case here, not an error the
        // person should ever be shown.
        lifecycleScope.launch {
            runCatching {
                SelfHealReports.drainOnStart(this@MainActivity, AppDeps.data(this@MainActivity).selfHeal)
            }
        }
        enableEdgeToEdge()
        setContent {
            // The look each half draws with: the person's choice for the half that is on screen, or
            // the shipped schemes when they have chosen nothing. Read from a snapshot so a change in
            // the picker redraws without a restart.
            val half = com.ramadanplus.ui.nav.AppModeStore.memory(this).value
            val choice = com.ramadanplus.ui.theme.ThemeChoiceMemory.of(this, half).value
            RamadanPlusTheme(choice = choice) {
                // The app is Arabic-first: RTL is the default direction, not a per-screen choice.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    // Publishes every testTag as a resource-id in the accessibility tree. Without it
                    // the UI dumps the harness reads carry no tags at all, so every tap-by-tag step
                    // silently fell through to a text guess: the adhkar door tap in the 08:44 run
                    // found no tag, tapped the bottom bar instead and landed on the home screen.
                    // It changes nothing that is drawn or read aloud; it only names what is already
                    // on screen so a check can say which control it touched.
                    Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                    RamadanPlusApp(
                        initialQuranSurah = intent.getStringExtra("openSurah")?.toIntOrNull(),
                        initialQuranAyah = intent.getIntExtra("openAyah", 0).takeIf { it > 0 },
                        initialQuranPage = intent.getIntExtra("openPage", 0).takeIf { it > 0 },
                        initialWorship = intent.getBooleanExtra(EXTRA_OPEN_WORSHIP, false),
                        initialConversation = intent.getStringExtra(EXTRA_OPEN_CONVERSATION),
                    )
                    }
                }
            }
        }
    }
}
