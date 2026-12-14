package com.ramadanplus.data.guest

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.ACCOUNT_KIND_EMAIL
import com.ramadanplus.data.model.ACCOUNT_KIND_GUEST
import com.ramadanplus.data.model.ACCOUNT_KIND_PHONE
import com.ramadanplus.data.model.AuthSession
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.net.TokenStore

/**
 * Whether this install already tried to make its guest account, kept durably between launches.
 *
 * The write must be on disk before it returns: the whole point of this flag is that a crash cannot
 * lose the fact that a call was about to be made.
 */
interface GuestFlags {
    fun read(): String?
    fun write(value: String)
}

/**
 * What the account tab says about the account on this phone.
 *
 * [NoAccount] is the ordinary state of a fresh install that has not reached the server yet - the app
 * is fully usable, and only the social features say they need a connection. [Unfinished] and [Lost]
 * both mean a guest account may already exist on the server and the phone no longer holds its
 * tokens; they are the states in which the app must NOT quietly create a second one.
 */
enum class GuestState {
    SignedIn,
    NoAccount,

    /** The server could not save a moment ago. Nothing is wrong with the phone or the app. */
    Capacity,
    Unfinished,
    Lost,
}

/** What [GuestAccount.ensure] did, so a caller can say something true about it. */
sealed interface GuestOutcome {
    /** There was already a session; nothing was called. */
    data object AlreadySignedIn : GuestOutcome

    /** A guest account was created on this call and its tokens are saved. */
    data object Created : GuestOutcome

    /** The request never reached the server, so no account was made and the next launch may try again. */
    data class Offline(val error: DataError) : GuestOutcome

    /** The request may have reached the server and its answer never arrived. No second call is made. */
    data class MayExist(val error: DataError) : GuestOutcome

    /** The flag says an account was created and the tokens are gone. Nothing was called. */
    data object Lost : GuestOutcome

    /** The account was destroyed on the server and the session on this phone was cleared. */
    data object Deleted : GuestOutcome

    /** The delete call failed; the session and the account are untouched. */
    data class DeleteFailed(val error: DataError) : GuestOutcome
}

/**
 * The guest account: one `POST /auth/anonymous` per install, ever.
 *
 * The rule this class exists for is in `HttpAccountsApi`: the deployed service answers 201 with a
 * brand new account on every call, so a second call does not sign the person back in, it abandons
 * the first account along with its points, its Fajr record and its friends. So the flag is written
 * BEFORE the call, and the only path that calls the endpoint again is an explicit one, after the
 * person has been told the old account is gone.
 *
 * Nothing here touches Android: the tokens, the flags, the device and the call are all handed in,
 * so the four cases that matter (second launch, offline first launch, an interrupted call, a lost
 * account) are checked by a JVM test rather than by watching a phone.
 *
 * MEASURED, 2026-12-11, by the backend stream: a second `POST /auth/anonymous` with the SAME device
 * id creates a second account and abandons the first; it does not return the existing one. That is
 * the whole reason the flag exists, and why nothing here retries on its own.
 */
class GuestAccount(
    private val tokens: TokenStore,
    private val flags: GuestFlags,
    private val device: () -> DeviceInfo,
    private val create: suspend (DeviceInfo) -> DataResult<AuthSession>,
    private val delete: suspend () -> DataResult<Unit> = {
        DataResult.Failure(DataError.NotConfigured("DELETE /accounts/me"))
    },
) {

    /** What the account tab draws. */
    fun state(): GuestState = when {
        tokens.read() != null -> GuestState.SignedIn
        flags.read() == CREATED -> GuestState.Lost
        flags.read() == ATTEMPTING -> GuestState.Unfinished
        capacity -> GuestState.Capacity
        else -> GuestState.NoAccount
    }

    /**
     * What the last call did, for this process only. Not persisted on purpose: it is a statement about
     * right now, and a capacity error from this morning says nothing about this evening.
     */
    @Volatile
    private var lastOutcome: GuestOutcome? = null

    private val capacity: Boolean
        get() = (lastOutcome as? GuestOutcome.Offline)?.error?.isCapacity == true

    /**
     * Called once at app start. Creates the guest account if this install has never tried, and does
     * nothing at all otherwise - including when an earlier attempt is unresolved, which is the case
     * that would otherwise cost the person their account.
     */
    suspend fun ensure(): GuestOutcome {
        if (tokens.read() != null) return GuestOutcome.AlreadySignedIn
        return when (flags.read()) {
            CREATED, ATTEMPTING -> GuestOutcome.Lost
            else -> createAccount()
        }
    }

    /**
     * Forgets the guest flag without touching the server.
     *
     * Signing out of an email account leaves this phone with no session, and the flag left over from
     * the original guest would read as "your old account is gone" on the account tab - a statement
     * about an account that was never lost. Clearing it says what is true: this install has no
     * account right now, and the next launch may make one. Nothing is deleted: that is [deleteAccount].
     */
    fun forgetGuestFlag() = flags.write("")

    /**
     * The one path that calls the endpoint again, and only from the "the old account is gone" state
     * where the person has been told so and pressed the button themselves.
     */
    suspend fun createNew(): GuestOutcome = createAccount()

    /**
     * Destroys the account on the server, then forgets it here.
     *
     * The order matters: the phone's session is cleared only after the server says the account is
     * gone, because clearing it first would leave an account nobody can reach and no way to delete
     * it. The flag goes back to "never tried" on success, because after a deletion there is nothing
     * on the server to protect and the next launch may make a fresh guest account.
     */
    suspend fun deleteAccount(): GuestOutcome {
        if (tokens.read() == null) return GuestOutcome.Lost
        return when (val result = delete()) {
            is DataResult.Success -> {
                tokens.clear()
                flags.write(NEVER)
                lastOutcome = null
                GuestOutcome.Deleted
            }
            is DataResult.Failure -> GuestOutcome.DeleteFailed(result.error)
        }
    }

    private suspend fun createAccount(): GuestOutcome {
        val outcome = createAccountAndRemember()
        lastOutcome = outcome
        return outcome
    }

    private suspend fun createAccountAndRemember(): GuestOutcome {
        // Written before the call, so a crash in the middle of it cannot look like "never tried".
        flags.write(ATTEMPTING)
        return when (val result = create(device())) {
            is DataResult.Success -> {
                tokens.save(result.value.tokens.copy(accountKind = ACCOUNT_KIND_GUEST))
                flags.write(CREATED)
                GuestOutcome.Created
            }
            is DataResult.Failure -> {
                if (result.error.createdNothing) {
                    // Nothing was written, so no account exists and the next launch may try again.
                    flags.write(NEVER)
                    GuestOutcome.Offline(result.error)
                } else {
                    GuestOutcome.MayExist(result.error)
                }
            }
        }
    }

    companion object {
        /** No attempt has been made from this install. */
        const val NEVER = "never"

        /** A call is in flight, or was in flight when the process died. */
        const val ATTEMPTING = "attempting"

        /** The server answered and the account exists. The only state that forbids another call. */
        const val CREATED = "created"
    }
}

/** The one server answer that means "nothing was written, try again later" rather than a bug. */
private val DataError.isCapacity: Boolean
    get() = this is DataError.Server && statusCode == 503

/**
 * True when the request never created anything, so the next launch may try again: no connection, no
 * host configured, or a server that answered before it got as far as writing.
 *
 * 503 is the one server answer that belongs here: `storage_exhausted` is the database's write
 * allowance, the backend writes nothing when it returns it, and the allowance comes back by itself
 * (measured: it trickles back rather than resetting at a fixed hour). A 500 is NOT here on purpose -
 * it may have created the account before it failed.
 */
private val DataError.createdNothing: Boolean
    get() = when (this) {
        is DataError.Transport, is DataError.NotConfigured -> true
        is DataError.Server -> statusCode == 503
        else -> false
    }
