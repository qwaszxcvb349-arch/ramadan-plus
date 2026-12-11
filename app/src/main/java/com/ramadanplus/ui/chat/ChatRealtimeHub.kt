package com.ramadanplus.ui.chat

import android.content.Context
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.chat.ChatRealtime
import com.ramadanplus.data.net.WebSocketChatSocket
import com.ramadanplus.ui.nav.AppDeps
import java.net.URLEncoder
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/**
 * The one realtime connection this process has, and the one place a pushed event is handed out.
 *
 * One socket, not one per screen: the service of the connection is the session, and two screens
 * that each opened their own would double every event and double every notification. A screen
 * subscribes while it is on screen and unsubscribes when it leaves; the connection itself stays.
 */
object ChatRealtimeHub {

    private val listeners = CopyOnWriteArrayList<(ChatEvent) -> Unit>()

    @Volatile
    private var loop: ChatRealtime? = null

    @Volatile
    private var worker: Thread? = null

    fun addListener(listener: (ChatEvent) -> Unit) {
        listeners += listener
    }

    fun removeListener(listener: (ChatEvent) -> Unit) {
        listeners -= listener
    }

    /** Starts the loop once. A second call is a no-op, so two entry points cannot race. */
    fun start(context: Context) {
        if (worker != null) return
        synchronized(this) {
            if (worker != null) return
            val app = context.applicationContext
            val realtime = ChatRealtime(
                socket = WebSocketChatSocket(),
                url = { socketUrl(app) },
                onEvent = { event ->
                    if (event is ChatEvent.NewMessage) {
                        runCatching { MessageNotifier.notify(app, event) }
                    }
                    for (listener in listeners) {
                        runCatching { listener(event) }
                    }
                },
            )
            loop = realtime
            worker = thread(name = "chat-realtime") { realtime.run() }
        }
    }

    fun stop() {
        val running = loop
        loop = null
        worker = null
        running?.stop()
    }

    /**
     * `wss://host/v1/ws?token=...`.
     *
     * The token is the same access token the REST calls use, encoded into the query because that
     * is the only place this service reads it. Null while there is no session: there is nothing to
     * listen for before an account exists.
     */
    fun socketUrl(context: Context): String? {
        val token = runCatching { AppDeps.session(context).tokens.read()?.accessToken }.getOrNull()
            ?: return null
        val base = AppDeps.BASE_URL
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")
            .trimEnd('/')
        return base + "/ws?token=" + URLEncoder.encode(token, "UTF-8")
    }
}
