package com.ramadanplus.data.net

import com.ramadanplus.data.DataError

/**
 * The server's own sentence, when it already said something a person should read.
 *
 * The service answers some refusals with a code and an Arabic message meant for the reader - the
 * storage one even carries the time it expects to be back. Replacing that with "a server error
 * happened" loses the only useful fact on the screen, and on 2026-12-11 it did: a phone with no
 * account showed a generic server error for a backend that was simply full, which reads as a broken
 * app rather than as "come back after two".
 */
object ServerMessages {

    /** Codes whose [DataError.Server.reason] is written for the reader, not for the log. */
    private val spokenCodes = setOf("storage_exhausted")

    fun arabicFor(error: DataError): String? {
        val server = error as? DataError.Server ?: return null
        if (server.serverCode !in spokenCodes) return null
        return server.reason.takeIf { it.isNotBlank() }
    }
}
