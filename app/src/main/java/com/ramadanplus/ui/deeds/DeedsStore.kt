package com.ramadanplus.ui.deeds

import android.content.Context
import java.util.UUID

/**
 * The worship loop on the device, in one private preferences file.
 *
 * It holds only what [WorshipSnapshot] describes. Nothing here is uploaded, and nothing here
 * needs an account: the loop has to work for a person who has not signed up, which is what the
 * specification asks for the basics.
 */
class DeedsStore(context: Context) : WorshipStorage {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun load(): WorshipSnapshot = WorshipSnapshot(
        ledger = SnapshotCodec.entriesFromRaw(readSet(KEY_LEDGER)),
        fajrDays = SnapshotCodec.fajrDaysFromRaw(readSet(KEY_FAJR)),
        swaps = SnapshotCodec.swapsFromRaw(readSet(KEY_SWAPS)),
    )

    override fun save(snapshot: WorshipSnapshot) {
        prefs.edit()
            .putStringSet(KEY_LEDGER, SnapshotCodec.entriesToRaw(snapshot.ledger))
            .putStringSet(KEY_FAJR, SnapshotCodec.fajrDaysToRaw(snapshot.fajrDays))
            .putStringSet(KEY_SWAPS, SnapshotCodec.swapsToRaw(snapshot.swaps))
            .apply()
    }

    /**
     * getStringSet hands back the set the framework holds; it is copied before anyone touches it,
     * because editing it in place is documented not to be persisted.
     */
    private fun readSet(key: String): Set<String> =
        prefs.getStringSet(key, emptySet()).orEmpty().toSet()

    companion object {
        private const val PREFS = "worship_loop"
        private const val KEY_LEDGER = "ledger"
        private const val KEY_FAJR = "fajr_days"
        private const val KEY_SWAPS = "deed_swaps"
        private const val KEY_USER = "local_user_id"

        /**
         * The id the deed plan is seeded from. Until accounts exist there is no account id, so a
         * random id is made once per install and kept: that gives the same plan on every launch,
         * and the plan is the one thing that would otherwise reshuffle when the app restarts.
         * When accounts arrive, the account id replaces this and the plan becomes the same on
         * every device, which is what the specification asks for.
         */
        fun localUserId(context: Context): String {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.getString(KEY_USER, null)?.let { return it }
            val created = "local-" + UUID.randomUUID().toString()
            prefs.edit().putString(KEY_USER, created).apply()
            return created
        }
    }
}
