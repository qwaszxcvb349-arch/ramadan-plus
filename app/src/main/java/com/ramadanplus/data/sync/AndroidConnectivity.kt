package com.ramadanplus.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The real connection, from the system's own callback.
 *
 * It asks two questions rather than one: is there a network, and does it have internet capability.
 * A phone on a wifi network with no route out answers yes to the first and no to the second, and an
 * app that treats that as online sits on a spinner instead of saying it is offline.
 */
class AndroidConnectivity(context: Context) : Connectivity {

    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val state = MutableStateFlow(currentlyOnline())

    override val isOnline: StateFlow<Boolean> = state.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            state.value = currentlyOnline()
        }

        override fun onLost(network: Network) {
            state.value = currentlyOnline()
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            state.value = currentlyOnline()
        }
    }

    /** Starts listening. Called once, from the application's own start-up. */
    fun start() {
        runCatching { manager?.registerDefaultNetworkCallback(callback) }
    }

    private fun currentlyOnline(): Boolean {
        val active = manager?.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(active) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
