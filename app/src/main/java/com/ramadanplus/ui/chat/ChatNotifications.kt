package com.ramadanplus.ui.chat

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ramadanplus.MainActivity
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.model.Message
import com.ramadanplus.notifications.AndroidNotificationPrefs
import com.ramadanplus.notifications.NotificationKind
import com.ramadanplus.notifications.NotificationSettingsStore

/**
 * What a message notification says, worked out without Android so it can be asserted.
 *
 * Two rules: a media message is named rather than drawn blank, and a message from an account that
 * no longer exists is attributed to «حساب محذوف» instead of a name the server refused to give.
 */
data class MessageNotification(
    val title: String,
    val body: String,
    val conversationId: String,
)

object MessageNotificationText {

    fun forMessage(message: Message): MessageNotification {
        val sender = when {
            message.senderDeleted -> ChatFormat.DELETED_ACCOUNT
            message.senderName.isNotBlank() -> message.senderName
            else -> ChatFormat.UNKNOWN_TITLE
        }
        val body = ChatFormat.mediaLabel(message.type, message.body)
        return MessageNotification(
            title = sender,
            body = body.ifEmpty { ChatFormat.NO_MESSAGES_YET },
            conversationId = message.conversationId,
        )
    }
}

/**
 * Posts one notification per new message, on its own channel, and says nothing about a
 * conversation that is open on screen.
 *
 * The switch it reads is the same «الرسائل» switch the notification settings screen writes, and
 * the permission it checks is the system's: an app that posted without either would be claiming a
 * delivery nobody asked for.
 */
object MessageNotifier {

    const val CHANNEL_ID = "messages"
    private const val NOTIFICATION_ID_BASE = 71_000

    /** The conversation currently on screen, so its own messages do not buzz. */
    @Volatile
    var openConversationId: String? = null

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "رسائل رمضان", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "إشعار بكل رسالة جديدة في RAMADAN CHAT"
            },
        )
    }

    /** True when this phone would actually show the notification. */
    fun allowed(context: Context): Boolean {
        val wanted = NotificationSettingsStore(AndroidNotificationPrefs(context)).isOn(NotificationKind.Messages)
        if (!wanted) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    /**
     * Posts a notification for one pushed message.
     *
     * Returns false when nothing was posted, and why: the switch is off, the phone refuses
     * notifications, or that conversation is already open. The caller does not need to know, but a
     * test and a report do.
     */
    fun notify(context: Context, event: ChatEvent.NewMessage): Boolean {
        val message = event.message
        if (message.senderId.isEmpty()) return false
        if (openConversationId == message.conversationId) return false
        if (!allowed(context)) return false
        ensureChannel(context)

        val content = MessageNotificationText.forMessage(message)
        val open = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_CONVERSATION, message.conversationId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            message.conversationId.hashCode(),
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .build()
        return try {
            NotificationManagerCompat.from(context)
                .notify(NOTIFICATION_ID_BASE + (message.conversationId.hashCode() and 0xFF), notification)
            true
        } catch (denied: SecurityException) {
            // The permission was revoked between the check and the post.
            false
        }
    }
}
