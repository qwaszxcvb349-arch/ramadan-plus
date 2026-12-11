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
import com.ramadanplus.selfheal.SelfHealRuntime
import com.ramadanplus.ui.RamadanPlusApp

class MainActivity : ComponentActivity() {

    companion object {
        /** Set by the adhan notification so tapping it lands on the prayer times. */
        const val EXTRA_OPEN_WORSHIP = "openWorship"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // First, so a crash during the rest of startup is recorded rather than lost: the handler
        // writes the incident to disk before the process dies, and the repair runs on the next start.
        SelfHealRuntime.install(this)
        // The alarm chain is rebuilt every time the app starts: a missed alarm, a reboot or a
        // cleared data store would otherwise silence the adhan with nothing on screen to say so.
        AdhanScheduler.scheduleNext(this)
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
