package no.trm.mobil

/**
 * Ren JVM-testbar logikk som beskytter mot at den første `onAvailable`-hendelsen ved
 * registrering av `ConnectivityManager.NetworkCallback` river ned pågående oppsett/onboarding.
 */
class NetworkChangeTracker {
    private var initialSeen = false
    private var currentHandle: Long? = null

    @Synchronized
    fun onAvailable(networkHandle: Long): Boolean {
        if (!initialSeen) {
            initialSeen = true
            currentHandle = networkHandle
            return false
        }
        if (currentHandle == networkHandle) {
            return false
        }
        currentHandle = networkHandle
        return true
    }

    @Synchronized
    fun onLost(networkHandle: Long): Boolean {
        if (currentHandle == networkHandle) {
            currentHandle = null
            return true
        }
        return false
    }

    @Synchronized
    fun reset(hasInitialNetwork: Boolean = true) {
        initialSeen = !hasInitialNetwork
        currentHandle = null
    }
}
