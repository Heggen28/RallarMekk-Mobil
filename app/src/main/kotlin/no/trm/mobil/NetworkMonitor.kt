package no.trm.mobil

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import java.util.concurrent.atomic.AtomicBoolean

class NetworkMonitor(
    context: Context,
    private val onRealNetworkChange: () -> Unit
) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val tracker = NetworkChangeTracker()
    private val registered = AtomicBoolean(false)

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (tracker.onAvailable(network.networkHandle)) {
                onRealNetworkChange()
            }
        }

        override fun onLost(network: Network) {
            if (tracker.onLost(network.networkHandle)) {
                onRealNetworkChange()
            }
        }
    }

    fun start() {
        if (registered.compareAndSet(false, true)) {
            val hasActive = cm.activeNetwork != null
            tracker.reset(hasInitialNetwork = hasActive)
            cm.registerDefaultNetworkCallback(callback)
        }
    }

    fun stop() {
        if (registered.compareAndSet(true, false)) {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Throwable) {
            }
            tracker.reset()
        }
    }
}
