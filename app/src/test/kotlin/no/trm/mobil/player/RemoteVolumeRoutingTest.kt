package no.trm.mobil.player

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteVolumeRoutingTest {

    @Test
    fun `clampDeviceVolume guarantees bounds even when snapshot exceeds maxVol`() {
        assertEquals(75 to 75, RemoteVolumeLogic.clampDeviceVolume(92, 75))
        assertEquals(10 to 0, RemoteVolumeLogic.clampDeviceVolume(-4, 5))
        assertEquals(100 to 100, RemoteVolumeLogic.clampDeviceVolume(120, 140))
    }

    @Test
    fun `computeSteppedVolume steps up and down within maxVol`() {
        assertEquals(48, RemoteVolumeLogic.computeSteppedVolume(45, 3, 80))
        assertEquals(80, RemoteVolumeLogic.computeSteppedVolume(79, 3, 80))
        assertEquals(0, RemoteVolumeLogic.computeSteppedVolume(2, -3, 80))
    }

    @Test
    fun `shouldKeepRemoteSessionAlive respects local priority auto and pause grace window`() {
        val phoneMac = "02:4c:00:00:00:01"
        val roomMac = "00:04:20:00:00:01"

        // Aktiv telefonspiller eller Android Auto overstyrer alltid ekstern økt
        assertFalse(
            RemoteVolumeLogic.shouldKeepRemoteSessionAlive(
                isLocalPlayerActive = true,
                isAutomotiveConnected = false,
                remoteMac = roomMac,
                phoneMac = phoneMac,
                mode = "play",
                isAppInForeground = true,
                elapsedSinceActiveMs = 0L
            )
        )
        assertFalse(
            RemoteVolumeLogic.shouldKeepRemoteSessionAlive(
                isLocalPlayerActive = false,
                isAutomotiveConnected = true,
                remoteMac = roomMac,
                phoneMac = phoneMac,
                mode = "play",
                isAppInForeground = true,
                elapsedSinceActiveMs = 0L
            )
        )
        // Samme MAC som telefonen avvises
        assertFalse(
            RemoteVolumeLogic.shouldKeepRemoteSessionAlive(
                isLocalPlayerActive = false,
                isAutomotiveConnected = false,
                remoteMac = phoneMac,
                phoneMac = phoneMac,
                mode = "play",
                isAppInForeground = true,
                elapsedSinceActiveMs = 0L
            )
        )
        // Aktiv avspilling på romspiller holdes i live både i forgrunn og bakgrunn
        assertTrue(
            RemoteVolumeLogic.shouldKeepRemoteSessionAlive(
                isLocalPlayerActive = false,
                isAutomotiveConnected = false,
                remoteMac = roomMac,
                phoneMac = phoneMac,
                mode = "play",
                isAppInForeground = false,
                elapsedSinceActiveMs = 999_999L
            )
        )
        // Pause i bakgrunnen holdes kun innenfor 3 minutters nådevindu
        assertTrue(
            RemoteVolumeLogic.shouldKeepRemoteSessionAlive(
                isLocalPlayerActive = false,
                isAutomotiveConnected = false,
                remoteMac = roomMac,
                phoneMac = phoneMac,
                mode = "pause",
                isAppInForeground = false,
                elapsedSinceActiveMs = 179_000L
            )
        )
        assertFalse(
            RemoteVolumeLogic.shouldKeepRemoteSessionAlive(
                isLocalPlayerActive = false,
                isAutomotiveConnected = false,
                remoteMac = roomMac,
                phoneMac = phoneMac,
                mode = "pause",
                isAppInForeground = false,
                elapsedSinceActiveMs = 180_000L
            )
        )
        // Stoppet sone frigir økten
        assertFalse(
            RemoteVolumeLogic.shouldKeepRemoteSessionAlive(
                isLocalPlayerActive = false,
                isAutomotiveConnected = false,
                remoteMac = roomMac,
                phoneMac = phoneMac,
                mode = "stop",
                isAppInForeground = true,
                elapsedSinceActiveMs = 0L
            )
        )
    }

    @Test
    fun `structural signature invalidates when remote device volume or zone changes`() {
        val base = Media3StateDiff.StructuralSignature(
            hasTrack = true,
            isPlaying = true,
            pbState = Player.STATE_READY,
            title = "Alltid Nyheter",
            artist = "NRK",
            album = "NRK Radio",
            artworkUriStr = "content://no.trm.mobil.artwork/art/abc",
            durationSec = 0,
            isLive = true,
            mediaId = "trm_cur_1",
            isRemoteMode = true,
            deviceVolume = 35,
            maxDeviceVolume = 90,
            remoteZoneLabel = "Stue"
        )
        assertFalse(Media3StateDiff.shouldInvalidate(base, base.copy(), expectedPosSec = 0, incomingPosSec = 0))
        assertTrue(Media3StateDiff.shouldInvalidate(base, base.copy(deviceVolume = 38), expectedPosSec = 0, incomingPosSec = 0))
        assertTrue(Media3StateDiff.shouldInvalidate(base, base.copy(remoteZoneLabel = "Kjøkken"), expectedPosSec = 0, incomingPosSec = 0))
    }

    @Test
    fun `car zone switch policy keeps sleeping phone selected and switches on car bluetooth or ssh`() {
        val phoneMac = "02:4c:00:00:00:01"

        // Regressjon: selv etter 45 sek hvile (phoneEnabled=false) beholdes telefonen valgt så den våkner i bilen
        assertTrue(CarZoneSwitchPolicy.shouldKeepSleepingPhoneSelected(savedIsPhone = true, slimPortBlocked = false))
        assertFalse(CarZoneSwitchPolicy.shouldKeepSleepingPhoneSelected(savedIsPhone = true, slimPortBlocked = true))
        assertFalse(CarZoneSwitchPolicy.shouldKeepSleepingPhoneSelected(savedIsPhone = false, slimPortBlocked = false))

        // Auto-bytte utløses av bil, Bluetooth-lyd, 5G/SSH-overgang eller oppstart med aktiv BT-lyd
        assertTrue(
            CarZoneSwitchPolicy.shouldAutoSwitchToPhone(
                phoneMac = phoneMac,
                slimPortBlocked = false,
                isAutomotiveOrCarMode = true,
                newlyConnectedBluetoothAudio = false,
                transitionedToRemoteSsh = false,
                isInitialProcessResolveWithBluetoothAudio = false
            )
        )
        assertTrue(
            CarZoneSwitchPolicy.shouldAutoSwitchToPhone(
                phoneMac = phoneMac,
                slimPortBlocked = false,
                isAutomotiveOrCarMode = false,
                newlyConnectedBluetoothAudio = true,
                transitionedToRemoteSsh = false,
                isInitialProcessResolveWithBluetoothAudio = false
            )
        )
        assertTrue(
            CarZoneSwitchPolicy.shouldAutoSwitchToPhone(
                phoneMac = phoneMac,
                slimPortBlocked = false,
                isAutomotiveOrCarMode = false,
                newlyConnectedBluetoothAudio = false,
                transitionedToRemoteSsh = true,
                isInitialProcessResolveWithBluetoothAudio = false
            )
        )
        assertTrue(
            CarZoneSwitchPolicy.shouldAutoSwitchToPhone(
                phoneMac = phoneMac,
                slimPortBlocked = false,
                isAutomotiveOrCarMode = false,
                newlyConnectedBluetoothAudio = false,
                transitionedToRemoteSsh = false,
                isInitialProcessResolveWithBluetoothAudio = true
            )
        )
        // Hjemme på LAN uten aktiv bil/Bluetooth skal siste hjemmesone beholdes
        assertFalse(
            CarZoneSwitchPolicy.shouldAutoSwitchToPhone(
                phoneMac = phoneMac,
                slimPortBlocked = false,
                isAutomotiveOrCarMode = false,
                newlyConnectedBluetoothAudio = false,
                transitionedToRemoteSsh = false,
                isInitialProcessResolveWithBluetoothAudio = false
            )
        )
        // Aldri bytt til telefon hvis :3483 er sperret på serveren
        assertFalse(
            CarZoneSwitchPolicy.shouldAutoSwitchToPhone(
                phoneMac = phoneMac,
                slimPortBlocked = true,
                isAutomotiveOrCarMode = true,
                newlyConnectedBluetoothAudio = true,
                transitionedToRemoteSsh = true,
                isInitialProcessResolveWithBluetoothAudio = true
            )
        )

        // Bluetooth-lydutgang (A2DP=8, BLE=26/27/30) kun for sink=true
        assertTrue(CarZoneSwitchPolicy.isBluetoothAudioSinkType(deviceType = 8, isSink = true))
        assertTrue(CarZoneSwitchPolicy.isBluetoothAudioSinkType(deviceType = 26, isSink = true))
        assertTrue(CarZoneSwitchPolicy.isBluetoothAudioSinkType(deviceType = 27, isSink = true))
        assertFalse(CarZoneSwitchPolicy.isBluetoothAudioSinkType(deviceType = 8, isSink = false))
        assertFalse(CarZoneSwitchPolicy.isBluetoothAudioSinkType(deviceType = 2, isSink = true))
    }
}
