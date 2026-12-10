package com.ramadanplus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.ramadanplus.core.design.RamadanPlusTheme
import com.ramadanplus.ui.RamadanPlusApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RamadanPlusTheme {
                // The app is Arabic-first: RTL is the default direction, not a per-screen choice.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    RamadanPlusApp(
                        initialQuranSurah = intent.getStringExtra("openSurah")?.toIntOrNull(),
                        initialQuranAyah = intent.getIntExtra("openAyah", 0).takeIf { it > 0 },
                        initialQuranPage = intent.getIntExtra("openPage", 0).takeIf { it > 0 },
                    )
                }
            }
        }
    }
}
