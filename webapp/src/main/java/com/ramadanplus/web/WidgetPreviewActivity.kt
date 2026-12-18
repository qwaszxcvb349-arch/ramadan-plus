package com.ramadanplus.web

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The widget's two sizes on screen, for the emulator to photograph.
 *
 * The launcher cannot be driven from a shell, so this shows the exact [android.widget.RemoteViews]
 * the widget host receives - the same builder, the same data - at the sizes a 4x2 and a 2x2 widget
 * get. It is a shell-only screen (`am start --es widgetPreview 1`), not part of the app's navigation.
 */
class WidgetPreviewActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#101418"))
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(24), dp(16), dp(24))
        }
        root.addView(label("٤×٢"))
        root.addView(render(wide = true, widthDp = 250, heightDp = 110))
        root.addView(label("٢×٢"))
        root.addView(render(wide = false, widthDp = 110, heightDp = 110))
        setContentView(root)
    }

    private fun label(text: String): TextView = TextView(this).apply {
        this.text = text
        setTextColor(Color.parseColor("#8FA3BF"))
        textSize = 14f
        setPadding(0, dp(8), 0, dp(6))
    }

    private fun render(wide: Boolean, widthDp: Int, heightDp: Int): android.view.View {
        val holder = LinearLayout(this)
        val views = PrayerWidgetProvider.views(this, wide)
        val inflated = views.apply(this, holder)
        holder.addView(
            inflated,
            LinearLayout.LayoutParams(dp(widthDp), dp(heightDp)).apply { bottomMargin = dp(12) },
        )
        return holder
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
