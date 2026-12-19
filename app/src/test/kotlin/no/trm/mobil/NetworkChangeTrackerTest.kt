package no.trm.mobil

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkChangeTrackerTest {

    @Test
    fun ignoresInitialOnAvailableAndTriggersOnRealNetworkSwitchOrLoss() {
        val tracker = NetworkChangeTracker()

        // Første onAvailable ved registrering må IKKE rive ned aktiv onboarding
        assertFalse(tracker.onAvailable(100L))
        // Samme nettverk igjen må heller ikke trigge
        assertFalse(tracker.onAvailable(100L))

        // Bytte til nytt nettverk (f.eks. Wi-Fi -> 5G) må trigge aktiv lukking + ny oppkobling
        assertTrue(tracker.onAvailable(200L))

        // Tap av gammelt nettverk skal ikke trigge dobbelt når nytt allerede er aktivt
        assertFalse(tracker.onLost(100L))

        // Tap av aktivt nettverk må trigge
        assertTrue(tracker.onLost(200L))
    }

    @Test
    fun triggersOnFirstAvailableNetworkWhenStartedOffline() {
        val tracker = NetworkChangeTracker()
        tracker.reset(hasInitialNetwork = false)

        // Startet i flymodus / kjeller uten nett -> første nettverk som dukker opp MÅ trigge
        assertTrue(tracker.onAvailable(300L))
        assertFalse(tracker.onAvailable(300L))
    }
}
