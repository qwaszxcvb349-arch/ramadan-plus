package com.ramadanplus.ui.worship

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat

/**
 * The device's last known position, coarse is enough.
 *
 * Prayer times move by about a minute per 20 km, so a city-level fix is all this needs, and asking
 * for coarse access is the smallest thing that answers the question. Everything is wrapped: a phone
 * with location switched off, a provider that does not exist, or a permission the person refused
 * all come back as null and the screen keeps the city it already had. Nothing here throws into the
 * UI, and nothing prompts on its own - the screen asks, and only when the person taps.
 */
object DeviceLocation {

    /** Whether the app is allowed to read a coarse position at all. */
    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * The last position any provider has, newest first, or null when there is none.
     *
     * Last known rather than a fresh fix on purpose: a request for a live fix can take minutes
     * indoors and needs a callback to cancel, while a position the phone already has answers the
     * question the screen is asking. A stale fix is still the right city.
     */
    fun lastFix(context: Context): Fix? {
        if (!hasPermission(context)) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        var best: Fix? = null
        for (provider in PROVIDERS) {
            val location = try {
                manager.getLastKnownLocation(provider)
            } catch (e: SecurityException) {
                null
            } catch (e: IllegalArgumentException) {
                // The provider is not on this device; the next one might be.
                null
            }
            if (location == null) continue
            if (best == null || location.time > best.atMillis) {
                best = Fix(location.latitude, location.longitude, location.time)
            }
        }
        return best
    }

    private val PROVIDERS = listOf(
        LocationManager.NETWORK_PROVIDER,
        LocationManager.GPS_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
}
