package com.ramadanplus.data.net

import com.ramadanplus.data.model.Tokens
import java.net.URLEncoder

/**
 * Where the backend lives.
 *
 * The contract fixes every path relative to `/v1` but the deployed host is announced separately,
 * so the host is configuration and never a literal in this code. While [baseUrl] is null every
 * call fails with [com.ramadanplus.data.DataError.NotConfigured] instead of inventing an answer.
 */
class BackendConfig(val baseUrl: String?) {

    val isConfigured: Boolean get() = !baseUrl.isNullOrBlank()

    /** Absolute URL for a contract path such as `/points`, with an encoded query. */
    fun endpoint(path: String, query: Map<String, String?> = emptyMap()): String {
        val base = requireNotNull(baseUrl) { "backend base URL is not configured" }.trimEnd('/')
        val encoded = query.entries
            .filter { it.value != null }
            .joinToString("&") { (name, value) -> "$name=" + URLEncoder.encode(value, "UTF-8") }
        return if (encoded.isEmpty()) base + path else base + path + "?" + encoded
    }

    companion object {
        /** The state until the host is announced: configured nowhere, honest everywhere. */
        val NotConfigured = BackendConfig(null)
    }
}

/**
 * Where the session tokens live between calls.
 *
 * The implementation that survives a process death (encrypted storage) belongs to the storage
 * stream; this interface is the seam, and [InMemoryTokenStore] is what tests and previews use.
 */
interface TokenStore {
    fun read(): Tokens?
    fun save(tokens: Tokens)
    fun clear()
}

/** Holds tokens for the life of the process. Never writes them to disk or to a log. */
class InMemoryTokenStore(initial: Tokens? = null) : TokenStore {

    @Volatile
    private var tokens: Tokens? = initial

    override fun read(): Tokens? = tokens

    override fun save(tokens: Tokens) {
        this.tokens = tokens
    }

    override fun clear() {
        tokens = null
    }
}
