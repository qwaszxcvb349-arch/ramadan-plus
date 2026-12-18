package com.ramadanplus.web

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * The dhikr reminder firing: start the voice, then put the next ring in the alarm clock.
 *
 * With the voice switched off in the page this does nothing at all - the alarm would not have been
 * placed, and if one survives from before the switch it is dropped here rather than speaking.
 */
class DhikrVoiceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra("repeat", false)) {
            // The repeating dhikr: same service, a fixed interval, armed again on the way out.
            if (!DhikrVoice.repeatEnabled(context)) {
                Log.i("RamadanPlusDhikr", "a repeat rang with the repeating dhikr off; nothing was read")
                return
            }
            val words = DhikrVoice.repeatText(context)
            runCatching {
                val service = Intent(context, DhikrVoiceService::class.java)
                    .setAction(DhikrVoiceService.ACTION_SPEAK)
                    .putExtra("text", words)
                    .putExtra("title", "ذكر متكرر")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(service)
                } else {
                    context.startService(service)
                }
            }.onFailure { Log.w("RamadanPlusDhikr", "could not start the voice service", it) }
            val again = DhikrVoice.rearmRepeat(context)
            Log.i("RamadanPlusDhikr", "repeating dhikr rang (" + words.length + " characters); rearmed=" + again)
            return
        }
        if (!DhikrVoice.enabled(context)) {
            Log.i("RamadanPlusDhikr", "the reminder rang with the voice off; nothing was read")
            DhikrVoice.cancel(context)
            return
        }
        val text = DhikrVoice.text(context)
        val service = Intent(context, DhikrVoiceService::class.java)
            .setAction(DhikrVoiceService.ACTION_SPEAK)
            .putExtra("text", text)
            .putExtra("title", DhikrVoice.title(context))
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(service)
            } else {
                context.startService(service)
            }
        }.onFailure { Log.w("RamadanPlusDhikr", "could not start the voice service", it) }
        val rearmed = DhikrVoice.rearm(context)
        Log.i("RamadanPlusDhikr", "dhikr reminder rang (" + text.length + " characters); rearmed=" + rearmed)
    }
}
