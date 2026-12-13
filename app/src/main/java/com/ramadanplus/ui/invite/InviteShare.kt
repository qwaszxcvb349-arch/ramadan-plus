package com.ramadanplus.ui.invite

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent

/**
 * The two things every one of these screens does to a code: puts it on the clipboard, and hands it to
 * whichever app the person picks.
 *
 * Both live in one place so the words that leave the phone are the same words whichever screen they
 * leave from, and so a code is never copied with a label that says something else.
 */
internal object InviteClipboard {

    fun copy(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}

/** One share sheet for a code or a link, with the caller's own chooser title. */
internal fun sharePlainText(context: Context, chooserTitle: String, body: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, body)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(Intent.createChooser(send, chooserTitle))
}
