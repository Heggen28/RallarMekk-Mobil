package no.trm.mobil.player

import no.trm.mobil.lyrion.NowPlayingState
import java.util.concurrent.Executor

/**
 * Looks up the favourite (or Pocket Casts star) state once per track for the media session, also while the app's
 * own screens are closed. Until the answer is known the heart is empty, and an empty heart can only add.
 */
internal class SessionFavoriteChecker(
    private val lookup: (mac: String, snap: NowPlayingState) -> Boolean?,
    private val executor: Executor,
    private val nowMs: () -> Long
) {
    private var knownKey = ""
    private var knownState = false
    private var pendingKey = ""
    private var failedKey = ""
    private var failedAtMs = 0L

    /** Starts a lookup if the state of this track is not known. [onResult] gets the key and the state. */
    fun check(mac: String, snap: NowPlayingState, onResult: (key: String, favorite: Boolean) -> Unit) {
        val key = keyOf(mac, snap)
        synchronized(this) {
            if (key.isEmpty() || key == knownKey || key == pendingKey) return
            if (key == failedKey && nowMs() - failedAtMs < RETRY_MS) return
            pendingKey = key
        }
        executor.execute {
            val state = runCatching { lookup(mac, snap) }.getOrNull()
            val accepted = synchronized(this) {
                if (pendingKey != key) {
                    false
                } else {
                    pendingKey = ""
                    if (state != null) {
                        knownKey = key
                        knownState = state
                    } else {
                        failedKey = key
                        failedAtMs = nowMs()
                    }
                    state != null
                }
            }
            if (accepted && state != null) onResult(key, state)
        }
    }

    /** The state was set or read elsewhere, so a running lookup for the track is out of date. */
    @Synchronized
    fun markKnown(mac: String, snap: NowPlayingState) {
        val key = keyOf(mac, snap)
        if (key.isEmpty()) return
        knownKey = key
        knownState = snap.isFavorite
        if (pendingKey == key) pendingKey = ""
    }

    /** The state found for this track, or null when it is not known yet. */
    @Synchronized
    fun knownState(mac: String, snap: NowPlayingState): Boolean? =
        knownState.takeIf { knownKey.isNotEmpty() && keyOf(mac, snap) == knownKey }

    companion object {
        private const val RETRY_MS = 15_000L

        fun keyOf(mac: String, snap: NowPlayingState): String {
            val id = if (snap.source == "pocket") snap.pocketEpisodeUuid.trim() else snap.trackUrl.trim()
            return if (mac.isBlank() || id.isEmpty()) "" else "${mac.lowercase()}|$id"
        }
    }
}
