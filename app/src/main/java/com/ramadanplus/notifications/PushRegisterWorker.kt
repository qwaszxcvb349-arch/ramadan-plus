package com.ramadanplus.notifications

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ramadanplus.ui.nav.AppDeps

/**
 * Tells the server where to reach this phone, once, as soon as there is a session.
 *
 * The poll worker already does this on every run, but a poll is up to a quarter of an hour away,
 * and two things cannot wait that long: a sign-in (the account the token belongs to may be a
 * different person from the one the server last heard about) and a token rotation (`onNewToken`),
 * after which the address the server holds is dead until something replaces it. Both enqueue this
 * worker, and it is a single unit of work under one name, so a rotation during a sign-in cannot
 * leave two registrations racing.
 *
 * It never reports success for a registration that did not happen: [PushRegistration.Failed]
 * retries, and a channel with no address ([PushRegistration.NotNeeded], [PushRegistration.NoChannel])
 * is done, because retrying would change nothing.
 */
class PushRegisterWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        Log.i(TAG, "register worker entered")
        if (!AppDeps.session(context).signedIn()) {
            Log.i(TAG, "register worker: no session yet, nothing to register")
            // Nothing to register against yet. Not a failure, and not worth a retry: the sign-in
            // that creates the session enqueues this worker again.
            return Result.success()
        }
        val push = AppDeps.push(context)
        Log.i(TAG, "register worker: channel=${push.channel}")
        if (push.channel != PushChannel.Fcm) {
            // Polling needs no address on the server, and a build with no channel has none to give.
            return Result.success()
        }
        // The runCatching protects the app from a registration failure; it must not also hide the
        // reason, which is how an empty push_tokens table went unnoticed for two runs.
        val registration = try {
            push.register(
                deviceId = AppDeps.deviceId(context),
                registrar = AppDeps.pushRegistrar(context),
            )
        } catch (failure: Exception) {
            Log.w(TAG, "register worker threw", failure)
            return Result.retry()
        }
        Log.i(TAG, "register worker outcome=$registration")
        return resultFor(registration)
    }

    companion object {
        private const val TAG = "PushRegister"

        /** One unit of work for the whole process: a second enqueue replaces the first. */
        const val NAME = "push-register"

        /**
         * What a registration outcome means for this worker.
         *
         * Only a refusal is worth retrying. A registered address is done, and the two outcomes that
         * say there was no address to send are done as well - retrying them would ask the same
         * question of the same phone and get the same answer.
         */
        fun resultFor(registration: PushRegistration): Result =
            when (PushRegisterDecision.next(registration)) {
                PushRegisterDecision.Next.Done -> Result.success()
                PushRegisterDecision.Next.Retry -> Result.retry()
            }

        /** Enqueues one registration, replacing any registration already waiting. */
        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<PushRegisterWorker>()
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                )
                .build()
            Log.i(TAG, "enqueueing a registration")
            WorkManager.getInstance(context)
                .enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
