package com.ramadanplus.web.social

import android.app.Activity
import com.ramadanplus.web.BuildConfig
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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
private const val REQUEST_PICTURE = 4711
private const val REQUEST_MIC = 4712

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
    private var pictures = HashMap<String, Bitmap>()
    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingButton: Button? = null
    private var player: MediaPlayer? = null
    private var pendingConversation: String? = null
    private var config: JSONObject? = null
    private lateinit var giftButton: TextView

    private val listening = AtomicBoolean(false)
    private var socket: ChatSocket? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The section's one switch. Off means the screens close themselves; no code is removed, so
        // the door can be opened again by flipping the flag.
        if (!BuildConfig.CHAT_ENABLED) {
            finish()
            return
        }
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
        loadConfig()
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
        giftButton = TextView(this).apply {
            text = "هدايا"
            setTextColor(Color.parseColor("#8FA3BF"))
            setPadding(28, 0, 28, 0)
            setOnClickListener {
                // Inside a conversation the gifts go to the person in front of you; on the list they
                // are the ones that arrived.
                val open = openConversation
                if (open != null) showGiftSheet(open) else showReceivedGifts()
            }
        }
        header.addView(back)
        header.addView(giftButton)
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

    /**
     * What the person reads when something fails.
     *
     * The server's own sentence wins when it is Arabic: it knows more about the refusal than a
     * sentence written here, and a rule the server owns should not be paraphrased by the app. The
     * rest are the cases a person can actually hit, said in the words that help.
     */
    private fun describe(failure: Exception): String {
        if (failure is SocialApi.Failure) {
            val said = failure.message.orEmpty()
            val arabic = said.any { it in '\u0600'..'\u06FF' }
            if (said.isNotBlank() && arabic && failure.status != 401 && failure.status != 403) return said
            return when {
                failure.code == "not_connected" ->
                    "مفيش صداقة بينكم، فمش ممكن تبدأ محادثة — ضيفه كصديق الأول من «أصدقائي»."
                failure.status == 413 -> "الملف كبير أو مساحتك خلصت — جرّب حاجة أصغر."
                failure.status == 415 -> "النوع ده مش مسموح — جرّب صورة أو تسجيل صوتي أو فيديو."
                failure.status == 429 -> "بعته كتير في وقت قصير — استنى شوية وجرّب تاني."
                else -> "مشكلة من السيرفر (" + failure.status + "): " + said
            }
        }
        return "مش قادر أكمل: " + (failure.message ?: failure.javaClass.simpleName)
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
        giftButton.text = "هدية"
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
        val items = ArrayList<JSONObject>()
        for (index in 0 until messages.length()) {
            messages.optJSONObject(index)?.let { items.add(it) }
        }
        items.reverse() // newest first, the way the list has always read
        if (items.isEmpty()) {
            items.add(JSONObject().put("type", "text").put("body", "مفيش رسائل — اكتب أول واحدة"))
        }
        list.adapter = messageAdapter(items)
        list.setOnItemClickListener(null)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /**
     * A row is not a string any more: an image message shows the picture and a voice message has a
     * button that plays it. Text rows keep «اتبعتت» on the message it describes.
     */
    private fun messageAdapter(items: List<JSONObject>): BaseAdapter = object : BaseAdapter() {
        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val message = items[position]
            val type = message.optString("type", "text")
            val mine = message.optJSONObject("sender")?.optString("user_id") == session.userId
            val mark = if (mine) " · اتبعتت" else ""
            val row = LinearLayout(this@SocialActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(7), dp(12), dp(7))
            }
            val caption = when (type) {
                "image" -> (if (mine) "أنا: صورة" else "صورة") + mark
                "voice" -> (if (mine) "أنا: رسالة صوتية" else "رسالة صوتية") + mark
                "video" -> (if (mine) "أنا: فيديو" else "فيديو") + mark
                "sticker" -> (if (mine) "أنا: ملصق" else "ملصق") + mark
                "gift" -> {
                    val meta = message.optJSONObject("metadata")
                    val what = listOf(meta?.optString("emoji").orEmpty(), meta?.optString("name_ar").orEmpty())
                        .filter { it.isNotBlank() }.joinToString(" ")
                    val words = message.optString("body").takeIf { it.isNotBlank() && it != "null" }
                    (if (mine) "أنا: هدية" else "هدية") + (if (what.isBlank()) "" else " " + what) + mark +
                        (if (words != null) "\n" + words else "")
                }
                "card" -> {
                    val meta = message.optJSONObject("metadata")
                    val what = listOf(meta?.optString("emoji").orEmpty(), meta?.optString("name_ar").orEmpty())
                        .filter { it.isNotBlank() }.joinToString(" ")
                    val thanking = meta?.optString("card_type") == "thank_you"
                    (if (mine) "أنا: " else "") + (if (thanking) "شكراً على" else "بطاقة") +
                        (if (what.isBlank()) "" else " " + what) + mark
                }
                else -> (if (mine) "أنا: " else "") + message.optString("body") + mark
            }
            row.addView(
                TextView(this@SocialActivity).apply {
                    text = caption
                    setTextColor(Color.parseColor("#E6EDF7"))
                    textSize = 15f
                },
            )
            val mediaId = message.optJSONObject("media")?.optString("id").orEmpty()
            when {
                type == "image" && mediaId.isNotEmpty() -> {
                    val picture = ImageView(this@SocialActivity).apply {
                        adjustViewBounds = true
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        tag = mediaId
                    }
                    row.addView(picture, LinearLayout.LayoutParams(dp(180), dp(180)))
                    showPicture(mediaId, picture)
                }
                type == "video" && mediaId.isNotEmpty() -> {
                    row.addView(
                        Button(this@SocialActivity).apply {
                            text = "شاهد"
                            isAllCaps = false
                            setBackgroundColor(Color.parseColor("#E8C268"))
                            setTextColor(Color.parseColor("#0B1220"))
                            setOnClickListener { playVideo(mediaId) }
                        },
                        LinearLayout.LayoutParams(dp(96), dp(44)),
                    )
                }
                type == "gift" && !mine -> {
                    val userGiftId = message.optJSONObject("metadata")?.optString("user_gift_id").orEmpty()
                    if (userGiftId.isNotEmpty()) {
                        row.addView(
                            Button(this@SocialActivity).apply {
                                text = "شكراً"
                                isAllCaps = false
                                setBackgroundColor(Color.parseColor("#1B2740"))
                                setTextColor(Color.parseColor("#E8C268"))
                                setOnClickListener { thankForGift(userGiftId) }
                            },
                            LinearLayout.LayoutParams(dp(96), dp(44)),
                        )
                    }
                }
                type == "voice" && mediaId.isNotEmpty() -> {
                    row.addView(
                        Button(this@SocialActivity).apply {
                            text = "سمّع"
                            isAllCaps = false
                            setBackgroundColor(Color.parseColor("#E8C268"))
                            setTextColor(Color.parseColor("#0B1220"))
                            setOnClickListener { playVoice(mediaId) }
                        },
                        LinearLayout.LayoutParams(dp(96), dp(44)),
                    )
                }
            }
            return row
        }
    }

    /** The bytes are behind an authorised route, so a picture is downloaded, not pointed at. */
    private fun showPicture(mediaId: String, view: ImageView) {
        pictures[mediaId]?.let {
            view.setImageBitmap(it)
            return
        }
        Thread {
            val bitmap = runCatching {
                val bytes = api.mediaBytes(mediaId)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
            if (bitmap == null) {
                Log.i("RamadanPlusChat", "picture " + mediaId + " did not load")
                return@Thread
            }
            pictures[mediaId] = bitmap
            runOnUiThread { if (view.tag == mediaId) view.setImageBitmap(bitmap) }
        }.start()
    }

    /** A video comes down the same authorised route a picture does, then plays in its own window. */
    private fun playVideo(mediaId: String) {
        run("بجيب الفيديو…") {
            val bytes = api.mediaBytes(mediaId)
            val file = File(cacheDir, "video-" + mediaId + ".mp4")
            file.writeBytes(bytes)
            runOnUiThread {
                runCatching {
                    val window = android.app.Dialog(this@SocialActivity)
                    val holder = LinearLayout(this@SocialActivity).apply { orientation = LinearLayout.VERTICAL }
                    val screen = android.widget.VideoView(this@SocialActivity).apply {
                        setVideoPath(file.absolutePath)
                        val controls = android.widget.MediaController(this@SocialActivity)
                        controls.setAnchorView(this)
                        setMediaController(controls)
                        setOnPreparedListener { it.start() }
                    }
                    holder.addView(screen, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(320)))
                    holder.addView(
                        Button(this@SocialActivity).apply {
                            text = "إغلاق"
                            isAllCaps = false
                            setOnClickListener { screen.stopPlayback(); window.dismiss() }
                        },
                    )
                    window.setContentView(holder)
                    window.show()
                    // The window was drawing a grey band under the button: the dialog took the whole
                    // height for a video and one button.
                    window.window?.setLayout(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    Log.i("RamadanPlusChat", "video window open " + mediaId)
                }.onFailure {
                    Log.i("RamadanPlusChat", "video " + mediaId + " did not play - " + it)
                    say("الفيديو مش راضٍ يتشغّل")
                }
            }
        }
    }

    private fun playVoice(mediaId: String) {
        run("بجيب الرسالة الصوتية…") {
            val bytes = api.mediaBytes(mediaId)
            val file = File(cacheDir, "play-" + mediaId + ".aac")
            file.writeBytes(bytes)
            runOnUiThread {
                runCatching {
                    player?.release()
                    player = MediaPlayer().apply {
                        setDataSource(file.absolutePath)
                        prepare()
                        start()
                    }
                    Log.i("RamadanPlusChat", "voice playing " + mediaId)
                    say("بشغّل الرسالة الصوتية…")
                }.onFailure {
                    Log.i("RamadanPlusChat", "voice " + mediaId + " did not play - " + it)
                    say("الرسالة الصوتية مش راضية تتشغل")
                }
            }
        }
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
        // A picture and a voice note sit beside the field, the same height as everything else in the
        // row. A message that is not text is a button here, not a typed word.
        val picture = Button(this).apply {
            text = "صورة"
            isAllCaps = false
            setBackgroundColor(Color.parseColor("#1B2740"))
            setTextColor(Color.parseColor("#E8C268"))
            setPadding(24, 0, 24, 0)
            setOnClickListener { pickPicture(conversationId) }
        }
        val voice = Button(this).apply {
            text = "صوت"
            isAllCaps = false
            setBackgroundColor(Color.parseColor("#1B2740"))
            setTextColor(Color.parseColor("#E8C268"))
            setPadding(24, 0, 24, 0)
            setOnClickListener { toggleRecording(conversationId) }
        }
        recordingButton = voice
        row.addView(send, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, fieldHeight))
        row.addView(picture, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, fieldHeight))
        row.addView(voice, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, fieldHeight))
        row.addView(input, LinearLayout.LayoutParams(0, fieldHeight, 1f))
        root.addView(row, root.childCount)
    }

    /**
     * The limits are the server's, not ours: `/config` says what a file may weigh and which types
     * it takes, so the picker and the size check follow it instead of a number typed into the app.
     */
    private fun loadConfig() {
        Thread {
            val fetched = runCatching { api.config() }.getOrNull()
            if (fetched == null) {
                Log.i("RamadanPlusChat", "config: could not be read; the server still checks every upload")
                return@Thread
            }
            config = fetched
            val bytes = fetched.optJSONObject("max_media_bytes")
            val types = fetched.optJSONObject("media_types")
            Log.i(
                "RamadanPlusChat",
                "config: image<=" + bytes?.optLong("image", 0) + " voice<=" + bytes?.optLong("voice", 0) +
                    " video<=" + bytes?.optLong("video", 0) +
                    " imageTypes=" + (types?.optJSONArray("image")?.length() ?: 0) +
                    " videoTypes=" + (types?.optJSONArray("video")?.length() ?: 0),
            )
        }.start()
    }

    private fun limitFor(kind: String): Long =
        config?.optJSONObject("max_media_bytes")?.optLong(kind, 0L) ?: 0L

    private fun megabytes(bytes: Long): String = (bytes / (1024 * 1024)).toString() + " ميجا"

    private fun pickerTypes(): Array<String> {
        val types = config?.optJSONObject("media_types")
        val wanted = ArrayList<String>()
        for (kind in listOf("image", "video")) {
            val list = types?.optJSONArray(kind) ?: continue
            for (index in 0 until list.length()) wanted.add(list.optString(index))
        }
        return if (wanted.isEmpty()) arrayOf("image/*", "video/*") else wanted.toTypedArray()
    }

    // ---------------------------------------------------------------- gifts

    /** The catalogue is the server's: fifteen Ramadan gifts, its names, its emoji. */
    private fun showGiftSheet(conversation: JSONObject) {
        run("بجيب الهدايا…") {
            val catalog = api.giftCatalog()
            val peer = conversation.optJSONObject("peer")
            val peerId = peer?.optString("user_id")?.takeIf { it.isNotBlank() }
                ?: peer?.optString("id").orEmpty()
            runOnUiThread {
                if (catalog.length() == 0) {
                    say("مفيش هدايا في الكتالوج")
                    return@runOnUiThread
                }
                val labels = ArrayList<String>()
                val ids = ArrayList<String>()
                for (index in 0 until catalog.length()) {
                    val gift = catalog.optJSONObject(index) ?: continue
                    labels.add(gift.optString("emoji") + "  " + gift.optString("name_ar"))
                    ids.add(gift.optString("id"))
                }
                android.app.AlertDialog.Builder(this@SocialActivity)
                    .setTitle("ابعت هدية")
                    .setItems(labels.toTypedArray()) { _, which ->
                        if (peerId.isBlank()) {
                            say("مش عارف أبعت لمين في المحادثة دي")
                            return@setItems
                        }
                        run("ببعت الهدية…") {
                            val sent = api.sendGift(peerId, ids[which], conversation.optString("id"))
                            Log.i("RamadanPlusChat", "gift sent " + ids[which] + " to " + peerId)
                            // The send answers with the message it wrote, so the bubble is drawn from
                            // that answer instead of waiting for the socket to come back with it.
                            val written = sent.optJSONObject("chat_message")
                            if (written != null) {
                                messages.put(written)
                                runOnUiThread { showMessages(); say("") }
                            } else {
                                messages = api.messages(conversation.optString("id"))
                                runOnUiThread { showMessages(); say("") }
                            }
                        }
                    }
                    .setNegativeButton("إغلاق", null)
                    .show()
            }
        }
    }

    private fun thankForGift(userGiftId: String) {
        val conversationId = openConversation?.optString("id") ?: return
        run("بشكر…") {
            api.thankForGift(userGiftId)
            Log.i("RamadanPlusChat", "thanked " + userGiftId)
            messages = api.messages(conversationId)
            runOnUiThread { showMessages(); say("") }
        }
    }

    private fun showReceivedGifts() {
        run("بجيب الهدايا اللي وصلت…") {
            val gifts = api.receivedGifts()
            runOnUiThread {
                val rows = ArrayList<String>()
                for (index in 0 until gifts.length()) {
                    val item = gifts.optJSONObject(index) ?: continue
                    val gift = item.optJSONObject("gift")
                    val from = displayName(item.optJSONObject("from")?.optString("display_name"))
                    rows.add(
                        (gift?.optString("emoji").orEmpty()) + " " + (gift?.optString("name_ar") ?: "هدية") +
                            " — من " + from,
                    )
                }
                if (rows.isEmpty()) rows.add("مفيش هدايا وصلت لسه")
                extras.removeAllViews()
                title.text = "هدايا وصلتني"
                list.adapter = rowAdapter(rows)
                list.setOnItemClickListener(null)
                say("")
                Log.i("RamadanPlusChat", "gifts received=" + gifts.length())
            }
        }
    }

    // ---------------------------------------------------------------- pictures and voice

    /**
     * A picture goes up as bytes, then a message points at it. It is shrunk first: the route takes
     * 8 MB and a modern phone photo is bigger than that, so a 1600-pixel JPEG is what travels.
     */
    private fun pickPicture(conversationId: String) {
        pendingConversation = conversationId
        val picker = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, pickerTypes())
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        runCatching { startActivityForResult(Intent.createChooser(picker, "اختار صورة"), REQUEST_PICTURE) }
            .onFailure { say("مفيش تطبيق صور على الجهاز") }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_PICTURE || resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        val conversationId = pendingConversation ?: return
        val mime = contentResolver.getType(uri) ?: "image/jpeg"
        val isVideo = mime.startsWith("video/")
        run(if (isVideo) "برفع الفيديو…" else "برفع الصورة…") {
            val size = contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            val limit = limitFor(if (isVideo) "video" else "image")
            if (limit > 0 && size > limit) {
                runOnUiThread { say("الملف " + megabytes(size) + " والمسموح " + megabytes(limit)) }
                return@run
            }
            val original = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("مش قادر أقرا الملف")
            if (isVideo) {
                // Video is not re-encoded: a phone records it in a type the server takes, and a
                // second encode would cost minutes and quality for nothing.
                val media = api.uploadMedia(original, "فيديو.mp4", mime, "video")
                Log.i("RamadanPlusChat", "video uploaded id=" + media.optString("id") + " bytes=" + original.size)
                api.sendMedia(conversationId, "video", media.optString("id"))
            } else {
                val shrunk = shrinkToJpeg(original)
                val media = api.uploadMedia(shrunk, "صورة.jpg", "image/jpeg", "image")
                Log.i("RamadanPlusChat", "picture uploaded id=" + media.optString("id") + " bytes=" + shrunk.size)
                api.sendMedia(conversationId, "image", media.optString("id"))
            }
            messages = api.messages(conversationId)
            // The row already says «اتبعتت»; a line under an empty chat only points at the space.
            runOnUiThread { showMessages(); say("") }
        }
    }

    private fun shrinkToJpeg(bytes: ByteArray): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return bytes
        val out = java.io.ByteArrayOutputStream()
        decoded.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return out.toByteArray()
    }

    private fun toggleRecording(conversationId: String) {
        if (recorder != null) {
            stopRecording(conversationId)
            return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
            say("محتاج إذن المايك عشان أسجّل")
            return
        }
        // AAC in an ADTS stream, not an MP4 container: the server reads the real type from the
        // bytes and refuses `video/mp4` for a voice note, which is what an .m4a sniffs as.
        val file = File(cacheDir, "voice-" + System.currentTimeMillis() + ".aac")
        val started = runCatching {
            val machine = if (android.os.Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
            machine.setAudioSource(MediaRecorder.AudioSource.MIC)
            machine.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
            machine.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            machine.setOutputFile(file.absolutePath)
            machine.prepare()
            machine.start()
            machine
        }.getOrNull()
        if (started == null) {
            say("مش قادر أبدأ التسجيل")
            return
        }
        recorder = started
        recordingFile = file
        recordingButton?.text = "إيقاف"
        say("بسجّل… دوس «إيقاف» لما تخلص")
    }

    private fun stopRecording(conversationId: String) {
        val machine = recorder ?: return
        val file = recordingFile
        recorder = null
        recordingFile = null
        recordingButton?.text = "صوت"
        runCatching { machine.stop() }
        runCatching { machine.release() }
        if (file == null || !file.exists() || file.length() == 0L) {
            say("التسجيل طلع فاضي")
            return
        }
        run("برفع الرسالة الصوتية…") {
            val media = api.uploadMedia(file.readBytes(), "رسالة.aac", "audio/aac", "voice")
            Log.i("RamadanPlusChat", "voice uploaded id=" + media.optString("id") + " bytes=" + file.length())
            api.sendMedia(conversationId, "voice", media.optString("id"))
            messages = api.messages(conversationId)
            runOnUiThread { showMessages(); say("") }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_MIC && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            say("الإذن اتقبل — دوس «صوت» تاني")
        }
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
        giftButton.text = "هدايا"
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
                                    // No line for it: the message itself is the news, and a
                                    // status under an empty chat pointed at nothing.
                                    run("") {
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
