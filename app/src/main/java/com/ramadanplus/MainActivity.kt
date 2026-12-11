package com.ramadanplus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.ramadanplus.core.design.RamadanPlusTheme
import com.ramadanplus.prayer.AdhanScheduler
import com.ramadanplus.ui.RamadanPlusApp
import com.ramadanplus.ui.nav.AppDeps
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        /** Set by the adhan notification so tapping it lands on the prayer times. */
        const val EXTRA_OPEN_WORSHIP = "openWorship"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The alarm chain is rebuilt every time the app starts: a missed alarm, a reboot or a
        // cleared data store would otherwise silence the adhan with nothing on screen to say so.
        AdhanScheduler.scheduleNext(this)
        // The guest account, once per install, off the main thread and never in front of the UI: the
        // app works fully without it (prayer times, adhan, adhkar, deeds are all on the device), and
        // only the social screens need a session. A first launch with no connection must not put a
        // spinner or an error between him and the app, so nothing here waits for the answer.
        lifecycleScope.launch {
            runCatching { AppDeps.guestAccount(this@MainActivity).ensure() }
        }
        // From here on the app catches up by itself. The watcher is started once for the process
        // and survives this screen: when the connection comes back it retries the work that was
        // waiting offline, so a phone that first ran with no network gets its account the moment
        // there is one, without anyone opening a screen.
        runCatching { AppDeps.sync(this) }
        enableEdgeToEdge()
        setContent {
            RamadanPlusTheme {
                // The app is Arabic-first: RTL is the default direction, not a per-screen choice.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    RamadanPlusApp(
                        initialQuranSurah = intent.getStringExtra("openSurah")?.toIntOrNull(),
                        initialQuranAyah = intent.getIntExtra("openAyah", 0).takeIf { it > 0 },
                        initialQuranPage = intent.getIntExtra("openPage", 0).takeIf { it > 0 },
                        initialWorship = intent.getBooleanExtra(EXTRA_OPEN_WORSHIP, false),
                    )
                }
            }
        }
    }
}
