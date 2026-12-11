package com.ramadanplus.ui.deeds

import android.content.Context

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

        // The per-install id that used to seed the deed plan lived here. It is gone on purpose:
        // the plan is seeded from the Ramadan cycle alone now, so nothing about this install can
        // reshuffle it. `RamadanDeedPlan` says why.
    }
}
