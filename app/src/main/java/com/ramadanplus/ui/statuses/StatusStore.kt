package com.ramadanplus.ui.statuses

import android.content.Context
import java.util.UUID

/**
 * The statuses this phone knows about, kept on the phone.
 *
 * Offline first, like the rest of the app: a status written with no connection is stored and shown to
 * the person who wrote it, marked as not yet sent, and the expiry clock starts when it is written -
 * because a status that waits three hours for a connection and then lives a day is a status nobody
 * expected. What this store cannot do is invent a friend's status: those arrive from the server or
 * they do not exist.
 *
 * Every read prunes what has expired, so a status is never shown past its day even if nothing else
 * ran in between.
 */
class StatusStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(nowMs: Long = System.currentTimeMillis()): List<StatusPost> {
        val stored = StatusCodec.decode(prefs.getString(KEY_POSTS, null))
        val live = StatusExpiry.live(stored, nowMs)
        if (live.size != stored.size) save(live)
        return live.sortedByDescending { it.createdAtMs }
    }

    /**
     * Writes a status of the person's own. [uploaded] says whether the server already has it, so the
     * screen can be honest about what has not gone out yet.
     */
    fun add(
        authorId: String,
        authorName: String,
        text: String,
        imageUri: String? = null,
        uploaded: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): StatusPost {
        val post = StatusPost(
            id = UUID.randomUUID().toString(),
            authorId = authorId,
            authorName = authorName,
            text = text.trim(),
            imageUri = imageUri,
            createdAtMs = nowMs,
            mine = true,
            uploaded = uploaded,
        )
        save(load(nowMs) + post)
        return post
    }

    /** Records that a friend's status was seen. My own statuses are never marked seen. */
    fun markSeen(id: String, nowMs: Long = System.currentTimeMillis()) {
        save(
            load(nowMs).map { post ->
                if (post.id == id && !post.mine && post.seenAtMs == null) post.copy(seenAtMs = nowMs) else post
            },
        )
    }

    fun delete(id: String, nowMs: Long = System.currentTimeMillis()) {
        save(load(nowMs).filterNot { it.id == id })
    }

    /** Marks a status of mine as accepted by the server. */
    fun markUploaded(id: String, nowMs: Long = System.currentTimeMillis()) {
        save(load(nowMs).map { post -> if (post.id == id) post.copy(uploaded = true) else post })
    }

    private fun save(posts: List<StatusPost>) {
        prefs.edit().putString(KEY_POSTS, StatusCodec.encode(posts)).apply()
    }

    private companion object {
        const val PREFS = "statuses"
        const val KEY_POSTS = "posts"
    }
}
