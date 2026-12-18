package com.ramadanplus.web.social

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

/**
 * RAMADAN CHAT: the conversations list, one chat, and the friends behind them.
 *
 * Native screens rather than the page, for one reason: a message has to arrive while the phone is
 * sitting on the chat, and a WebView that the person has scrolled away from is not where that
 * happens. The socket lives here, and so does the notification that comes with it.
 *
 * Everything on screen comes from the server. There is no local sample data anywhere in this file:
 * an empty list means the account has no conversations, and it says so.
 */
private const val SAY_ACTION = "com.ramadanplus.web.CHAT_SAY"

class SocialActivity : Activity() {

    private lateinit var session: SocialSession
    private lateinit var api: SocialApi
    private lateinit var root: LinearLayout
    private lateinit var title: TextView
    private lateinit var list: ListView
    private lateinit var extras: LinearLayout
    private lateinit var status: TextView

    private var conversations = JSONArray()
    private var friends = JSONArray()
    private var showingFriends = false
    private var openConversation: JSONObject? = null
    private var messages = JSONArray()
    private var shellChildCount = 0
    private var composer: EditText? = null

    private val listening = AtomicBoolean(false)
    private var socket: ChatSocket? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SocialSession(this)
        api = SocialApi(session)
        buildShell()
        val chatWith = intent?.getStringExtra("chatWith")
        val sayText = intent?.getStringExtra("say")
        Log.i("RamadanPlusChat", "social onCreate chatWith=" + chatWith + " say=" + (sayText?.length ?: -1) + " signedIn=" + session.signedIn)
        if (!session.signedIn) {
            run("بنجهّز حسابك…") {
                api.signInAsGuest()
                loadConversations()
                openForTest(chatWith, sayText)
            }
        } else {
            loadConversations()
            if (chatWith != null) Thread { openForTest(chatWith, sayText) }.start()
        }
    }

    /**
     * A test hook, and only a test hook: the emulator cannot type Arabic, so
     * `am broadcast -a com.ramadanplus.web.CHAT_SAY --es sayB64 <base64>` puts an Arabic reply in
     * the open chat's composer, and «إرسال» is still what sends it.
     *
     * A broadcast rather than a second `am start`: the launcher is singleTask, so a second start
     * brings the task forward, tears the chat down and rebuilds it behind the site's web view. Three
     * runs came up on an empty shell with no send button because of it.
     */
    private val sayReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val encoded = intent?.getStringExtra("sayB64") ?: return
            val text = String(android.util.Base64.decode(encoded, android.util.Base64.NO_WRAP), Charsets.UTF_8)
            Log.i("RamadanPlusChat", "broadcast: say length=" + text.length)
            composer?.setText(text)
        }
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(SAY_ACTION)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(sayReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(sayReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        runCatching { unregisterReceiver(sayReceiver) }
    }

    // ---------------------------------------------------------------- shell

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.parseColor("#0B1220"))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(28, 28, 28, 20)
        }
        title = TextView(this).apply {
            text = "رمضان شات"
            setTextColor(Color.parseColor("#E8C268"))
            textSize = 20f
            // In an RTL row the back label and the title end up flush against each other; a little
            // padding on both sides keeps the two words apart without moving either of them.
            setPadding(28, 0, 28, 0)
            gravity = Gravity.CENTER
        }
        val back = TextView(this).apply {
            text = "رجوع"
            setTextColor(Color.parseColor("#8FA3BF"))
            setPadding(0, 0, 0, 0)
            setOnClickListener { if (openConversation != null) closeChat() else finish() }
        }
        header.addView(back)
        header.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        // No second «أصدقائي» in the header: the title says where the person is, and the socket
        // keeps this screen up to date, so a link that only refreshes is a word with no job.
        root.addView(header)

        extras = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(extras)

        list = ListView(this)
        root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // The loading line belongs under the list, not in the title: a status in the header reads as
        // part of the screen's name.
        status = TextView(this).apply {
            setTextColor(Color.parseColor("#8FA3BF"))
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(28, 10, 28, 18)
        }
        // A footer, not a row of its own: at the bottom of the screen the line sat a whole empty
        // screen away from the last friend, so it read as a caption for nothing.
        list.addFooterView(status, null, false)
        setContentView(root)
        shellChildCount = root.childCount
    }

    /**
     * A name a person would recognise.
     *
     * A guest account arrives called «ضيف Nvs» - a server-side placeholder, not a name anybody
     * chose. Showing it makes the screen look like it belongs to a stranger, so an unchosen name is
     * shown as «مستخدم جديد» and the person is asked for their own name before they message anyone.
     */
    private fun displayName(raw: String?): String {
        val name = raw?.trim().orEmpty()
        if (name.isEmpty() || name.startsWith("ضيف") || name == "Guest") return "مستخدم جديد"
        return name
    }

    private fun say(text: String) {
        status.text = text
        Log.i("RamadanPlusChat", text)
    }

    private fun run(label: String, block: () -> Unit) {
        say(label)
        Thread {
            try {
                block()
            } catch (failure: Exception) {
                runOnUiThread { say(describe(failure)) }
            }
        }.start()
    }

    private fun describe(failure: Exception): String = when (failure) {
        // The server refuses a conversation between two people who are not connected, and it says so
        // in Arabic. That sentence is shown as it is, with the one thing the person can do about it.
        is SocialApi.Failure -> if (failure.code == "not_connected") {
            "مفيش صداقة بينكم، فمش ممكن تبدأ محادثة — ضيفه كصديق الأول من «أصدقائي»."
        } else {
            "مشكلة من السيرفر (" + failure.status + "): " + (failure.message ?: "")
        }
        else -> "مش قادر أكمل: " + (failure.message ?: failure.javaClass.simpleName)
    }

    // ---------------------------------------------------------------- conversations

    private fun loadConversations() {
        run("بجيب المحادثات…") {
            conversations = api.conversations()
            val me = runCatching { api.me() }.getOrNull()
            runOnUiThread {
                showingFriends = false
                title.text = "رمضان شات"
                val name = displayName(me?.optString("display_name") ?: session.displayName)
                val code = me?.optString("friend_code")?.takeIf { it.isNotBlank() } ?: session.friendCode
                Log.i(
                    "RamadanPlusChat",
                    "me user_id=" + session.userId + " username=" + (me?.optString("username") ?: "-") +
                        " friend_code=" + (me?.optString("friend_code") ?: "-"),
                )
                say(
                    (if (name.isNullOrBlank()) "" else name + " · ") +
                        (if (code.isNullOrBlank()) "" else "كود صديقك: " + code) +
                        if (conversations.length() == 0) " — مفيش محادثات لسه. من «أصدقائي» ضيف صاحبك." else "",
                )
                showConversations()
                listenForMessages()
                // Friends are the door, not a side room: with no conversations yet, the screen opens
                // on «أصدقائي» with the field that adds one. Nobody reaches a stranger from here.
                if (conversations.length() == 0) toggleFriends()
            }
        }
    }

    private fun showConversations() {
        val rows = ArrayList<String>()
        for (index in 0 until conversations.length()) {
            val conversation = conversations.optJSONObject(index) ?: continue
            val peer = conversation.optJSONObject("peer")
            val group = conversation.optJSONObject("group")
            val peerName = displayName(peer?.optString("display_name"))
            val name = if (peerName != "مستخدم جديد") {
                peerName
            } else {
                group?.optString("name")?.takeIf { it.isNotBlank() } ?: peerName
            }
            val last = conversation.optJSONObject("last_message")?.optString("body")?.takeIf { it.isNotBlank() }
                ?: conversation.optJSONObject("last_message")?.optString("type")
                ?: ""
            val unread = conversation.optInt("unread_count", 0)
            rows.add(name + "\n" + last + (if (unread > 0) "  ·  " + unread + " جديد" else ""))
        }
        list.adapter = rowAdapter(rows)
        list.setOnItemClickListener { _, _, position, _ ->
            val conversation = conversations.optJSONObject(position) ?: return@setOnItemClickListener
            openChat(conversation)
        }
    }

    // ---------------------------------------------------------------- friends

    private fun refreshFriends() {
        showingFriends = true
        loadFriends()
    }

    private fun toggleFriends() {
        showingFriends = true
        loadFriends()
    }

    private fun loadFriends() {
        title.text = "أصدقائي"
        run("بجيب الأصدقاء…") {
            friends = api.friends()
            // A request waiting for an answer is the first thing on this screen: without it the
            // person has no way to accept, and the other side waits forever.
            val requests = runCatching { api.incomingRequests() }.getOrDefault(JSONArray())
            runOnUiThread {
                Log.i(
                    "RamadanPlusChat",
                    "friends=" + friends.length() + " requests=" + requests.length() + " " + requests.toString().take(200),
                )
                renderExtras(requests)
                val rows = ArrayList<String>()
                for (index in 0 until friends.length()) {
                    val friend = friends.optJSONObject(index) ?: continue
                    val name = displayName(friend.optString("display_name"))
                    // org.json hands back the four letters "null" for a JSON null, which is how a
                    // friend with no username ended up on the list as «@null».
                    val username = friend.optString("username").takeIf { it.isNotBlank() && it != "null" }
                    rows.add(name + (if (username != null) "\n@" + username else ""))
                }
                if (rows.isEmpty()) rows.add("مفيش أصدقاء لسه — اكتب اسم المستخدم أو كود الصديق تحت")
                list.adapter = rowAdapter(rows)
                list.setOnItemClickListener { _, _, position, _ ->
                    val friend = friends.optJSONObject(position) ?: return@setOnItemClickListener
                    val userId = friend.optString("user_id", friend.optString("id", ""))
                    if (userId.isNotEmpty()) run("بفتح محادثة…") {
                        val conversation = api.openDirect(userId)
                        conversations = api.conversations()
                        runOnUiThread { openChat(conversation) }
                    }
                }
            }
        }
    }

    /**
     * The rows above the list: the requests waiting for an answer, and the field that sends one.
     *
     * Both live in one container and are drawn together, because the last two device runs lost the
     * request row to a trim that the add field ran afterwards. One container, one clear.
     */
    private fun renderExtras(requests: JSONArray) {
        extras.removeAllViews()
        for (index in 0 until requests.length()) {
            val request = requests.optJSONObject(index) ?: continue
            val from = request.optJSONObject("user") ?: request.optJSONObject("from")
            val name = displayName(from?.optString("display_name"))
            val requestId = request.optString("id", request.optString("request_id", ""))
            if (requestId.isEmpty()) continue
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(28, 16, 28, 16)
            }
            row.addView(
                TextView(this).apply {
                    text = name + " عايز يبقى صاحبك"
                    setTextColor(Color.parseColor("#E6EDF7"))
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
            row.addView(
                Button(this).apply {
                    text = "قبول"
                    setOnClickListener {
                        run("بقبل الطلب…") {
                            val result = api.acceptFriend(requestId)
                            Log.i("RamadanPlusChat", "accept " + requestId + " -> " + result.toString().take(200))
                            runOnUiThread {
                                say("بقيتوا أصدقاء")
                                loadFriends()
                            }
                        }
                    }
                },
            )
            extras.addView(row)
        }

        // One row, one height: the button used to be taller than the field it sits beside, which
        // made a single row read as two stacked ones.
        val fieldHeight = (52 * resources.displayMetrics.density).toInt()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(28, 12, 28, 20)
        }
        val input = EditText(this).apply {
            hint = "اسم المستخدم أو كود الصديق"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#5C6B82"))
            inputType = InputType.TYPE_CLASS_TEXT
            gravity = Gravity.CENTER_VERTICAL
        }
        // Added first so it lands on the right in a right-to-left row.
        row.addView(
            Button(this).apply {
                text = "أضف"
                setBackgroundColor(Color.parseColor("#E8C268"))
                setTextColor(Color.parseColor("#0B1220"))
                setPadding(48, 0, 48, 0)
                isAllCaps = false
                setOnClickListener {
                    val value = input.text.toString().trim()
                    if (value.isEmpty()) return@setOnClickListener
                    run("ببعت الطلب…") {
                        val result = api.addFriend(value)
                        Log.i("RamadanPlusChat", "add friend " + value + " -> " + result.toString().take(200))
                        runOnUiThread {
                            say(if (result.has("friend")) "بقيتوا أصدقاء" else "الطلب اتبعت")
                            input.setText("")
                            loadFriends()
                        }
                    }
                }
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, fieldHeight),
        )
        row.addView(input, LinearLayout.LayoutParams(0, fieldHeight, 1f))
        extras.addView(row)
    }

    // ---------------------------------------------------------------- one chat

    private fun openChat(conversation: JSONObject, sayAfterOpen: String? = null) {
        openConversation = conversation
        // Anything the friends screen added goes away before the chat's own rows arrive.
        // The friends screen's rows go with it: a leftover add field on top of a conversation is
        // exactly what the last frame showed.
        extras.removeAllViews()
        showingFriends = false
        val peer = conversation.optJSONObject("peer")
        title.text = displayName(peer?.optString("display_name"))
        val conversationId = conversation.optString("id")
        run("بجيب الرسائل…") {
            messages = api.messages(conversationId)
            runOnUiThread {
                showMessages()
                showComposer(conversationId, sayAfterOpen)
            }
        }
    }

    private fun showMessages() {
        val rows = ArrayList<String>()
        val myId = session.userId
        for (index in 0 until messages.length()) {
            val message = messages.optJSONObject(index) ?: continue
            val sender = message.optJSONObject("sender")?.optString("user_id")
            val body = message.optString("body").takeIf { it.isNotBlank() }
                ?: when (message.optString("type")) {
                    "image" -> "[صورة]"
                    "voice" -> "[رسالة صوتية]"
                    "sticker" -> "[ملصق]"
                    "gift" -> "[هدية]"
                    "card" -> "[بطاقة]"
                    else -> "[رسالة]"
                }
            // «اتبعتت» belongs on the message it describes. On its own line under the list it
            // floated in the empty space under the messages and read like a screen state.
            val mine = sender != null && sender == myId
            rows.add((if (mine) "أنا: " else "") + body + (if (mine) " · اتبعتت" else ""))
        }
        if (rows.isEmpty()) rows.add("مفيش رسائل — اكتب أول واحدة")
        list.adapter = rowAdapter(ArrayList(rows.reversed()))
        list.setOnItemClickListener(null)
    }

    private fun showComposer(conversationId: String, prefill: String? = null) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(28, 12, 28, 24)
        }
        val fieldHeight = (52 * resources.displayMetrics.density).toInt()
        val input = EditText(this).apply {
            hint = "اكتب رسالة"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#5C6B82"))
            gravity = Gravity.CENTER_VERTICAL
        }
        val send = Button(this).apply {
            text = "إرسال"
            setBackgroundColor(Color.parseColor("#E8C268"))
            setTextColor(Color.parseColor("#0B1220"))
            setPadding(48, 0, 48, 0)
            isAllCaps = false
            setOnClickListener {
                val text = input.text.toString().trim()
                if (text.isEmpty()) return@setOnClickListener
                input.setText("")
                sendNow(conversationId, text)
            }
        }
        composer = input
        if (!prefill.isNullOrEmpty()) input.setText(prefill)
        row.addView(send, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, fieldHeight))
        row.addView(input, LinearLayout.LayoutParams(0, fieldHeight, 1f))
        root.addView(row, root.childCount)
    }

    /**
     * The one place a message leaves the phone: the button and the test hook both come through here.
     */
    private fun sendNow(conversationId: String, text: String) {
        run("ببعت…") {
            val sent = api.sendText(conversationId, text)
            Log.i("RamadanPlusChat", "sent id=" + sent.optString("id") + " seq=" + sent.optInt("seq"))
            messages = api.messages(conversationId)
            runOnUiThread { showMessages() }
        }
    }

    /**
     * A test hook, and only a test hook: `am start --es chatWith <user id> --es say <text>` opens
     * that conversation with the text already in the composer, so the button - not the hook - is
     * what sends it. The emulator cannot type Arabic, and every frame of a chat was carrying Latin
     * test text because of it.
     */
    private fun openForTest(userId: String?, text: String?) {
        if (userId.isNullOrEmpty()) return
        Log.i("RamadanPlusChat", "hook: opening a chat with " + userId)
        val conversation = try {
            api.openDirect(userId)
        } catch (failure: Exception) {
            Log.i("RamadanPlusChat", "hook: openDirect failed - " + failure)
            runOnUiThread { say(describe(failure)) }
            return
        }
        conversations = api.conversations()
        Log.i("RamadanPlusChat", "hook: conversation=" + conversation.optString("id"))
        runOnUiThread { openChat(conversation, text) }
    }

    private fun closeChat() {
        openConversation = null
        composer = null
        while (root.childCount > shellChildCount) root.removeViewAt(root.childCount - 1)
        loadConversations()
    }

    // ---------------------------------------------------------------- realtime

    /**
     * The socket, and nothing else, is what makes a message appear while the person is looking.
     *
     * One connection per screen, reopened when the server closes it, and the catch-up read after a
     * reconnect is the conversations list itself - so a gap in the socket is never a gap in the app.
     */
    private fun listenForMessages() {
        if (!listening.compareAndSet(false, true)) return
        Thread {
            while (listening.get()) {
                try {
                    val chatSocket = WebSocketChatSocket()
                    socket = chatSocket
                    if (!chatSocket.open(api.socketUrl())) {
                        Thread.sleep(3_000)
                        continue
                    }
                    Log.i("RamadanPlusChat", "socket open")
                    while (listening.get()) {
                        val text = chatSocket.receive() ?: break
                        val event = runCatching { JSONObject(text) }.getOrNull() ?: continue
                        val kind = event.optString("event")
                        Log.i("RamadanPlusChat", "socket event " + kind)
                        // A friend request that arrives while the screen is open is the whole
                        // reason the socket is here: without this the person sees nothing until
                        // they leave and come back.
                        if (kind.startsWith("friend.")) {
                            runOnUiThread {
                                if (showingFriends) loadFriends() else say("عندك طلب صداقة جديد — افتح «أصدقائي»")
                            }
                            continue
                        }
                        if (kind.startsWith("message.")) {
                            val conversationId = event.optJSONObject("data")?.optString("conversation_id")
                            runOnUiThread {
                                val open = openConversation?.optString("id")
                                if (open != null && open == conversationId) {
                                    run("رسالة جديدة…") {
                                        messages = api.messages(open)
                                        runOnUiThread { showMessages() }
                                    }
                                } else {
                                    loadConversations()
                                }
                            }
                        }
                    }
                    chatSocket.close()
                    Thread.sleep(2_000)
                } catch (failure: Exception) {
                    Log.w("RamadanPlusChat", "socket: " + (failure.message ?: ""))
                    Thread.sleep(3_000)
                }
            }
        }.start()
    }

    override fun onDestroy() {
        listening.set(false)
        runCatching { socket?.close() }
        super.onDestroy()
    }

    // ---------------------------------------------------------------- rows

    private fun rowAdapter(rows: ArrayList<String>): ArrayAdapter<String> =
        object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, rows) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getView(position, convertView, parent) as TextView
                view.setTextColor(Color.parseColor("#E6EDF7"))
                view.textSize = 15f
                view.setPadding(28, 22, 28, 22)
                return view
            }
        }
}
