package com.ramadanplus.web

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The widget's four shapes on screen, for the emulator to photograph.
 *
 * The launcher cannot be driven from a shell, so this shows the exact [android.widget.RemoteViews]
 * the widget host receives - the same builder, the same times - at the sizes Android gives a 2x2, a
 * 4x1, a 4x2 and a 4x4. The theme is passed in, so both the night and the day shapes can be seen
 * without changing the phone's settings.
 *
 * A shell-only screen, not part of the app: `am start -n com.ramadanplus.web/.MainActivity
 * --ez widgetPreview true --es widgetTheme night`. The flag is `--ez`, a boolean: the activity reads
 * it with getBooleanExtra, and the first version of this comment said `--es`, which sends a string
 * and is silently false - two runs photographed a permission dialog instead of a widget.
 */
class WidgetPreviewActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val night = intent?.getStringExtra("widgetTheme") != "day"
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(if (night) "#101418" else "#E8E2D6"))
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(10), dp(8), dp(10))
        }
        for ((label, shape, width, height) in listOf(
            listOf("hero ٢×٢", PrayerWidgetProvider.Shape.HERO, 110, 110),
            listOf("strip ٤×١", PrayerWidgetProvider.Shape.STRIP, 250, 60),
            listOf("full ٤×٢", PrayerWidgetProvider.Shape.FULL, 250, 110),
            listOf("big ٤×٤", PrayerWidgetProvider.Shape.BIG, 250, 250),
        )) {
            root.addView(
                TextView(this).apply {
                    text = label as String
                    setTextColor(Color.parseColor(if (night) "#8FA3BF" else "#5A6472"))
                    textSize = 12f
                    setPadding(0, dp(6), 0, dp(3))
                },
            )
            root.addView(
                render(shape as PrayerWidgetProvider.Shape, night, width as Int, height as Int),
                LinearLayout.LayoutParams(dp(width as Int), dp(height as Int)),
            )
        }
        setContentView(root)
    }

    private fun render(shape: PrayerWidgetProvider.Shape, night: Boolean, width: Int, height: Int): android.view.View {
        val views = PrayerWidgetProvider.views(this, shape, night)
        return views.apply(this, LinearLayout(this))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
