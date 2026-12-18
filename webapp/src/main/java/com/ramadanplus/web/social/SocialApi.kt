package com.ramadanplus.web.social

import org.json.JSONArray
import org.json.JSONObject

/**
 * RAMADAN CHAT and the friends around it, over the documented API.
 *
 * Every call here is one route from `docs/API_SPECIFICATION.md`, and the ones used are the ones the
 * backend confirmed on the deployed server: conversations, messages, friends and the socket. The
 * routes the backend has not verified (reactions, pins, search, edit, forward) are not called from
 * here, so nothing in the app depends on a promise.
 */
class SocialApi(private val session: SocialSession) {

    class Failure(val status: Int, val code: String?, message: String) : Exception(message)

    private fun requireToken(): String = session.accessToken
        ?: throw Failure(401, "no_session", "مفيش جلسة — لازم تسجيل دخول")

    /** Creates the guest account the API offers, once per install. */
    fun signInAsGuest(): JSONObject {
        val body = JSONObject()
            .put("device_id", session.deviceId)
            .put("device_name", android.os.Build.MODEL ?: "android")
            .put("platform", "android")
        val response = Http.request("POST", "/auth/anonymous", body = body)
        if (!response.ok) throw failure(response)
        val json = response.json()
        session.store(json.optJSONObject("user"), json.optJSONObject("tokens"))
        return json
    }

    fun refreshIfPossible() {
        val refresh = session.refreshToken ?: return
        val response = Http.request("POST", "/auth/refresh", body = JSONObject().put("refresh_token", refresh))
        if (response.ok) {
            val json = response.json()
            session.store(json.optJSONObject("user"), json.optJSONObject("tokens") ?: json)
        }
    }

    fun me(): JSONObject {
        val response = call("GET", "/me")
        val user = response.optJSONObject("user") ?: response
        session.updateUser(user)
        return user
    }

    fun setUsername(username: String): JSONObject {
        val response = call("PUT", "/me/username", JSONObject().put("username", username))
        val user = response.optJSONObject("user") ?: response
        session.updateUser(user)
        return user
    }

    fun friends(): JSONArray = arrayOf(call("GET", "/friends"))

    /** Requests waiting for this account's answer. The route needs the direction spelled out. */
    fun incomingRequests(): JSONArray = arrayOf(call("GET", "/friends/requests?direction=incoming"))

    fun outgoingRequests(): JSONArray = arrayOf(call("GET", "/friends/requests?direction=outgoing"))

    fun addFriend(usernameOrCode: String): JSONObject {
        val trimmed = usernameOrCode.trim()
        val body = if (trimmed.length == 6 && trimmed.all { it.isLetterOrDigit() } && trimmed.uppercase() == trimmed) {
            JSONObject().put("friend_code", trimmed)
        } else {
            JSONObject().put("username", trimmed)
        }
        return call("POST", "/friends/requests", body)
    }

    fun acceptFriend(requestId: String): JSONObject =
        call("POST", "/friends/requests/" + requestId + "/accept", JSONObject())

    fun conversations(): JSONArray = arrayOf(call("GET", "/conversations"))

    fun openDirect(userId: String): JSONObject =
        call("POST", "/conversations/direct", JSONObject().put("user_id", userId))

    fun messages(conversationId: String, limit: Int = 50): JSONArray =
        arrayOf(call("GET", "/conversations/" + conversationId + "/messages?limit=" + limit))

    /**
     * Everything after [sinceSeq], oldest first, for the catch-up after the socket drops.
     *
     * The backend's own contract: `{items, has_more, last_seq}`, repeat with the new `last_seq` until
     * `has_more` is false. This is what makes a dropped socket a pause rather than a lost message,
     * and it is why the chat never has to re-read the last page and sort it.
     */
    fun messagesSince(conversationId: String, sinceSeq: Long, limit: Int = 50): JSONObject =
        call(
            "GET",
            "/conversations/" + conversationId + "/messages?since_seq=" + sinceSeq + "&limit=" + limit,
        )

    /**
     * One message, with the idempotency key the API asks for.
     *
     * `client_id` is made once per send and reused if the same send is retried, so a retry after a
     * timeout returns the first message instead of posting a second copy.
     */
    fun sendText(conversationId: String, text: String, clientId: String = java.util.UUID.randomUUID().toString()): JSONObject {
        val body = JSONObject()
            .put("client_id", clientId)
            .put("type", "text")
            .put("body", text)
        val response = call("POST", "/conversations/" + conversationId + "/messages", body)
        return response.optJSONObject("message") ?: response
    }

    /**
     * `POST /media` — the only multipart route. The server reads the real type from the bytes, so the
     * kind and the limits are its call: image 8 MB, voice 5 MB, sticker 1 MB.
     */
    fun uploadMedia(bytes: ByteArray, filename: String, mime: String, kind: String): JSONObject {
        var response = Http.upload("/media", requireToken(), "file", filename, mime, bytes, mapOf("kind" to kind))
        if (response.status == 401) {
            refreshIfPossible()
            response = Http.upload("/media", requireToken(), "file", filename, mime, bytes, mapOf("kind" to kind))
        }
        if (!response.ok) throw failure(response)
        return response.json()
    }

    /** A message that points at an uploaded file instead of carrying text. */
    fun sendMedia(
        conversationId: String,
        type: String,
        mediaId: String,
        clientId: String = java.util.UUID.randomUUID().toString(),
    ): JSONObject {
        val body = JSONObject()
            .put("client_id", clientId)
            .put("type", type)
            .put("media_id", mediaId)
        val response = call("POST", "/conversations/" + conversationId + "/messages", body)
        return response.optJSONObject("message") ?: response
    }

    fun mediaBytes(mediaId: String): ByteArray = Http.bytes("/media/" + mediaId, requireToken())

    /**
     * The server's own numbers: what a file may weigh, how much room the account has, and which
     * types it takes. Read once at open, so a limit lives in one place and a change reaches the app
     * without a new build.
     */
    fun config(): JSONObject {
        // No token: the route is public, and asking for one made it fail on a first launch, when the
        // guest account is still being made in the background.
        val response = Http.request("GET", "/config")
        if (!response.ok) throw Failure(response.status, null, "HTTP " + response.status)
        return response.json()
    }

    /** The server's gift list: fifteen Ramadan gifts, its names, its emoji. */
    fun giftCatalog(): JSONArray = arrayOf(call("GET", "/gifts/catalog"))

    /**
     * Sending a gift. With a conversation it should also land as a `gift` message in that chat; the
     * server does not write that row yet, so the chat shows a gift only once it does.
     */
    fun sendGift(toUserId: String, giftId: String, conversationId: String?, message: String? = null): JSONObject {
        val body = JSONObject()
            .put("to_user_id", toUserId)
            .put("gift_id", giftId)
        if (conversationId != null) body.put("conversation_id", conversationId)
        if (!message.isNullOrBlank()) body.put("message", message)
        return call("POST", "/gifts", body)
    }

    fun receivedGifts(): JSONArray = arrayOf(call("GET", "/gifts/received"))

    fun sentGifts(): JSONArray = arrayOf(call("GET", "/gifts/sent"))

    fun thankForGift(userGiftId: String): JSONObject = call("POST", "/gifts/" + userGiftId + "/thank", JSONObject())

    fun socketUrl(): String =
        Http.BASE.replaceFirst("https://", "wss://") + "/ws?token=" + requireToken()

    private fun call(method: String, path: String, body: JSONObject? = null): JSONObject {
        var response = Http.request(method, path, requireToken(), body)
        if (response.status == 401) {
            refreshIfPossible()
            response = Http.request(method, path, requireToken(), body)
        }
        if (!response.ok) throw failure(response)
        if (response.body.isBlank()) return JSONObject()
        return runCatching { response.json() }.getOrElse { JSONObject().put("raw", response.body) }
    }

    /** `GET /conversations` and friends answer with a list envelope; this unwraps either shape. */
    private fun arrayOf(json: JSONObject): JSONArray =
        json.optJSONArray("items") ?: json.optJSONArray("conversations") ?: json.optJSONArray("friends")
            ?: json.optJSONArray("requests") ?: json.optJSONArray("messages") ?: JSONArray()

    private fun failure(response: Http.Response): Failure {
        val error = runCatching { response.json().optJSONObject("error") }.getOrNull()
        return Failure(
            response.status,
            error?.optString("code"),
            error?.optString("message") ?: ("HTTP " + response.status),
        )
    }
}
