package com.ramadanplus.ui.worship

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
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

    /**
     * Watch for positions while the screen is up, and stop when it is not.
     *
     * The last known position alone is not enough on a fresh install: the permission dialog means the
     * first read happens before any fix can exist, so a person who allows location would sit on the
     * default city until they left the screen and came back. This asks for positions as they arrive
     * instead. Coarse access is all it needs and all it asks for. Returns the function that stops it.
     */
    fun watch(context: Context, onFix: (Fix) -> Unit): () -> Unit {
        if (!hasPermission(context)) return {}
        val manager = context.getSystemService(LocationManager::class.java) ?: return {}
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                onFix(Fix(location.latitude, location.longitude, location.time))
            }
        }
        var watching = false
        for (provider in PROVIDERS) {
            try {
                if (!manager.isProviderEnabled(provider)) continue
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                watching = true
            } catch (e: SecurityException) {
                // The permission went away between the check and the request; nothing to watch.
            } catch (e: IllegalArgumentException) {
                // The provider is not on this device; the next one might be.
            }
        }
        return {
            if (watching) {
                try {
                    manager.removeUpdates(listener)
                } catch (e: SecurityException) {
                    // Nothing left to remove if the permission is gone.
                }
            }
        }
    }
}
