package no.trm.mobil.ui

import no.trm.mobil.lyrion.LyrionPlayer
import org.junit.Assert.assertEquals
import org.junit.Test

class ZoneRecencySortTest {

    private fun player(
        id: String,
        name: String,
        connected: Boolean = true,
        isPlaying: Boolean = false
    ) = LyrionPlayer(
        id = id,
        name = name,
        model = "squeezebox",
        modelName = "Touch",
        connected = connected,
        power = true,
        isPlaying = isPlaying
    )

    @Test
    fun `selected zone is first, MRU connected follow in order, offline sink to bottom`() {
        val players = listOf(
            player("aa:01", "Kjeller", connected = true),
            player("aa:02", "Soverom", connected = false),
            player("aa:03", "Stue", connected = true, isPlaying = false),
            player("aa:04", "Bad", connected = true, isPlaying = true),
            player("aa:05", "Telefon", connected = true),
            player("aa:06", "Kjøkken", connected = true)
        )

        val sorted = RoonController.sortPlayersByRecency(
            players = players,
            selectedMac = "aa:06",
            recentMacs = listOf("aa:02", "aa:03", "aa:01"),
            phoneMac = "aa:05"
        )

        assertEquals(
            listOf("aa:06", "aa:03", "aa:01", "aa:04", "aa:05", "aa:02"),
            sorted.map { it.id }
        )
    }

    @Test
    fun `pickFallbackRemoteZone skips phone MAC and prefers MRU connected remote player`() {
        val phoneMac = "02:4c:00:00:00:01"
        val players = listOf(
            player(phoneMac, "Telefon", connected = true, isPlaying = true),
            player("aa:01", "Touch Stue", connected = true, isPlaying = false),
            player("aa:02", "Touch Soverom", connected = false, isPlaying = false),
            player("aa:03", "Touch Kjøkken", connected = true, isPlaying = true)
        )

        val mruConnected = RoonController.pickFallbackRemoteZone(
            players = players,
            excludedPhoneMac = phoneMac,
            recentMacs = listOf("aa:02", phoneMac, "aa:01", "aa:03")
        )
        assertEquals("aa:01", mruConnected?.id)

        val fallbackToPlaying = RoonController.pickFallbackRemoteZone(
            players = players,
            excludedPhoneMac = phoneMac,
            recentMacs = listOf(phoneMac, "aa:02")
        )
        assertEquals("aa:03", fallbackToPlaying?.id)
    }

    @Test
    fun `on server LAN keeps all players in primary list and leaves dropdown empty`() {
        val players = listOf(
            player("aa:06", "Kjøkken", connected = true),
            player("aa:05", "Telefon", connected = true),
            player("aa:03", "Stue", connected = true),
            player("aa:01", "Kjeller", connected = true)
        )

        val part = RoonController.partitionPlayersForZoneSheet(
            players = players,
            selectedMac = "aa:06",
            recentMacs = listOf("aa:06", "aa:03"),
            phoneMac = "aa:05",
            isOnServerLan = true
        )

        assertEquals(listOf("aa:06", "aa:05", "aa:03", "aa:01"), part.primaryPlayers.map { it.id })
        assertEquals(emptyList<String>(), part.dropdownPlayers.map { it.id })
    }

    @Test
    fun `outside server LAN when remote player is selected keeps only selected player and phone at top`() {
        val players = listOf(
            player("aa:06", "Radio 64", connected = true),
            player("aa:03", "Stue", connected = true, isPlaying = true),
            player("aa:01", "Kjeller", connected = true),
            player("aa:05", "Telefon", connected = true),
            player("aa:02", "Soverom", connected = false)
        )

        val part = RoonController.partitionPlayersForZoneSheet(
            players = players,
            selectedMac = "aa:06",
            recentMacs = listOf("aa:06", "aa:03", "aa:01"),
            phoneMac = "aa:05",
            isOnServerLan = false
        )

        assertEquals(listOf("aa:06", "aa:05"), part.primaryPlayers.map { it.id })
        assertEquals(listOf("aa:03", "aa:01", "aa:02"), part.dropdownPlayers.map { it.id })
    }

    @Test
    fun `outside server LAN when phone is selected keeps phone and most recent non-phone player at top`() {
        val players = listOf(
            player("aa:05", "Telefon", connected = true),
            player("aa:03", "Radio 64", connected = true),
            player("aa:01", "Kjeller", connected = true),
            player("aa:04", "Bad", connected = true, isPlaying = true)
        )

        val withRecent = RoonController.partitionPlayersForZoneSheet(
            players = players,
            selectedMac = "aa:05",
            recentMacs = listOf("aa:05", "aa:03", "aa:01"),
            phoneMac = "aa:05",
            isOnServerLan = false
        )
        assertEquals(listOf("aa:05", "aa:03"), withRecent.primaryPlayers.map { it.id })
        assertEquals(listOf("aa:01", "aa:04"), withRecent.dropdownPlayers.map { it.id })

        val withoutRecent = RoonController.partitionPlayersForZoneSheet(
            players = players,
            selectedMac = "aa:05",
            recentMacs = listOf("aa:05"),
            phoneMac = "aa:05",
            isOnServerLan = false
        )
        assertEquals(listOf("aa:05"), withoutRecent.primaryPlayers.map { it.id })
        assertEquals(listOf("aa:03", "aa:01", "aa:04"), withoutRecent.dropdownPlayers.map { it.id })
    }
}
