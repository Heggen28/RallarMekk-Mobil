package no.trm.mobil.player

import android.content.Context
import android.content.SharedPreferences
import androidx.media3.common.MediaMetadata
import no.trm.mobil.R
import no.trm.mobil.lyrion.NowPlayingState
import java.util.concurrent.Executors

data class PersistedPhonePlayback(
    val trackKey: String,
    val source: String,
    val title: String,
    val subtitle: String,
    val artist: String,
    val album: String,
    val badge: String,
    val artworkUrl: String?,
    val posSec: Int,
    val durationSec: Int,
    val isLive: Boolean,
    val channel: String,
    val lagSec: Int,
    val queueIndexZeroBased: Int,
    val queueTotal: Int,
    val trackId: String,
    val trackUrl: String,
    val resumeMediaId: String,
    val pocketUuid: String,
    val storytelBookId: String,
    val updatedAtEpochMs: Long
) {
    fun toSeededNowPlayingState(): NowPlayingState = NowPlayingState(
        mode = "pause",
        power = true,
        title = title,
        subtitle = subtitle,
        artist = artist,
        album = album,
        badge = badge.ifBlank { "RallarMekk" },
        source = source.ifBlank { "music" },
        isLive = isLive,
        channel = channel,
        lagSec = lagSec,
        posSec = posSec.coerceAtLeast(0),
        durationSec = durationSec.coerceAtLeast(0),
        artworkPath = artworkUrl,
        fallbackArtworkPath = null,
        queueIndex = if (queueTotal > 0 && queueIndexZeroBased >= 0) queueIndexZeroBased + 1 else 0,
        queueTotal = queueTotal,
        trackId = trackId,
        trackUrl = trackUrl
    )
}

data class ListeningHistoryEntry(
    val entryKey: String,
    val mediaId: String,
    val serviceTag: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val mediaType: Int,
    val posSec: Int,
    val durationSec: Int,
    val playedAtEpochMs: Long
)

/**
 * Ren JVM-testbar logikk og Base64-linjeserialisering for varig avspillingsposisjon og lyttehistorikk.
 * Ingen `android.*` eller `org.json.*`-avhengigheter så den testes direkte i `:app` JVM unit tests.
 */
object PhonePlaybackStateCodec {

    private const val HEADER_LAST = "TRM_LAST_V1"
    private const val HEADER_HIST = "TRM_HIST_V1"

    fun computeTrackKey(np: NowPlayingState): String {
        val cleanTitle = np.title.trim()
        if (NowPlayingState.isIdleTitle(cleanTitle)) return ""
        val src = np.source.trim().lowercase().ifBlank { "music" }
        val idPart = when {
            np.isLive && np.channel.isNotBlank() -> np.channel.trim().lowercase()
            np.trackId.isNotBlank() -> np.trackId.trim()
            np.trackUrl.isNotBlank() -> np.trackUrl.substringBefore('?').trim()
            else -> "$cleanTitle|${np.artist.trim()}|${np.album.trim()}"
        }
        return "$src|$idPart"
    }

    fun mergeSnapshotPreservingProgress(
        previous: PersistedPhonePlayback?,
        incoming: NowPlayingState,
        activeMediaIdHint: String = "",
        pocketUuidHint: String = "",
        storytelBookIdHint: String = "",
        nowMs: Long = System.currentTimeMillis(),
        fallbackTitle: String = "Playback"
    ): PersistedPhonePlayback? {
        val key = computeTrackKey(incoming)
        if (key.isEmpty()) {
            return previous
        }
        val sameTrack = previous != null && previous.trackKey == key
        val nearEndPreviously = sameTrack &&
            previous!!.durationSec > 30 &&
            previous.posSec >= previous.durationSec - 8

        val effectivePosSec = when {
            incoming.isLive -> 0
            sameTrack && !nearEndPreviously && (incoming.mode == "stop" || incoming.posSec <= 2) && previous!!.posSec > 3 ->
                maxOf(incoming.posSec.coerceAtLeast(0), previous.posSec)
            sameTrack && !nearEndPreviously && incoming.posSec < previous!!.posSec && previous.posSec - incoming.posSec <= 2 ->
                previous.posSec
            else -> incoming.posSec.coerceAtLeast(0)
        }

        val effectiveDurSec = when {
            incoming.durationSec > 0 -> incoming.durationSec
            sameTrack -> previous!!.durationSec
            else -> 0
        }

        val qIdxZero = if (incoming.queueIndex > 0) {
            incoming.queueIndex - 1
        } else if (sameTrack && incoming.mode == "stop") {
            previous!!.queueIndexZeroBased
        } else {
            -1
        }

        val effMediaId = activeMediaIdHint.trim().ifBlank {
            if (sameTrack) previous!!.resumeMediaId else derivePlayableMediaId(incoming)
        }
        val effPocketUuid = pocketUuidHint.trim().ifBlank {
            if (sameTrack) previous!!.pocketUuid else ""
        }
        val effStorytelBookId = storytelBookIdHint.trim().ifBlank {
            if (sameTrack) previous!!.storytelBookId else ""
        }

        return PersistedPhonePlayback(
            trackKey = key,
            source = incoming.source.ifBlank { "music" },
            title = incoming.title.ifBlank { if (sameTrack) previous!!.title else fallbackTitle },
            subtitle = incoming.subtitle.ifBlank { incoming.artist },
            artist = incoming.artist,
            album = incoming.album,
            badge = incoming.badge.ifBlank { if (sameTrack) previous!!.badge else "RallarMekk" },
            artworkUrl = incoming.artworkPath ?: incoming.fallbackArtworkPath ?: (if (sameTrack) previous!!.artworkUrl else null),
            posSec = effectivePosSec,
            durationSec = effectiveDurSec,
            isLive = incoming.isLive,
            channel = incoming.channel,
            lagSec = if (incoming.isLive) incoming.lagSec else 0,
            queueIndexZeroBased = qIdxZero,
            queueTotal = if (incoming.queueTotal > 0) incoming.queueTotal else if (sameTrack) previous!!.queueTotal else 0,
            trackId = incoming.trackId.ifBlank { if (sameTrack) previous!!.trackId else "" },
            trackUrl = incoming.trackUrl.ifBlank { if (sameTrack) previous!!.trackUrl else "" },
            resumeMediaId = effMediaId,
            pocketUuid = effPocketUuid,
            storytelBookId = effStorytelBookId,
            updatedAtEpochMs = nowMs
        )
    }

    fun applyPreservedPosToSnapshot(
        incoming: NowPlayingState,
        persisted: PersistedPhonePlayback?
    ): NowPlayingState {
        if (persisted == null) return incoming
        val inKey = computeTrackKey(incoming)
        if (inKey.isEmpty() && incoming.mode == "stop") {
            return persisted.toSeededNowPlayingState()
        }
        if (inKey == persisted.trackKey && !incoming.isLive && incoming.posSec < persisted.posSec &&
            (incoming.mode == "stop" || incoming.posSec <= 2)
        ) {
            return incoming.copy(
                posSec = persisted.posSec,
                durationSec = if (incoming.durationSec > 0) incoming.durationSec else persisted.durationSec,
                artworkPath = incoming.artworkPath ?: persisted.artworkUrl
            )
        }
        return incoming
    }

    fun deriveServiceTag(np: NowPlayingState, libraryLabel: String = "Library"): String {
        val src = np.source.trim().lowercase()
        val badgeLow = np.badge.trim().lowercase()
        val urlLow = np.trackUrl.trim().lowercase()
        return when {
            src == "storytel" || badgeLow.contains("storytel") -> "Storytel"
            src == "pocket" || badgeLow.contains("pocket") -> "Pocket Casts"
            src == "nrk_live" || src == "nrk_prog" || badgeLow.contains("nrk") -> "NRK Radio"
            badgeLow.contains("tidal") || urlLow.contains("tidal") -> "TIDAL"
            badgeLow.contains("spot") || urlLow.contains("spotify") -> "Spotify"
            else -> libraryLabel
        }
    }

    fun derivePlayableMediaId(np: NowPlayingState): String {
        if (np.isLive && np.channel.isNotBlank()) {
            return "${AutoMenuCodec.PLAY_NRK_LIVE}${np.channel.trim()}"
        }
        val src = np.source.trim().lowercase()
        if (src == "storytel") {
            return AutoMenuCodec.PLAY_ST_RESUME
        }
        if (src == "nrk_prog" && np.channel.isNotBlank()) {
            return "${AutoMenuCodec.PLAY_NRK_LATEST}serie:${np.channel.trim()}"
        }
        val numericId = np.trackId.trim().toLongOrNull()
        if (numericId != null && numericId > 0L) {
            return "${AutoMenuCodec.PLAY_TRACK_ID}${np.trackId.trim()}"
        }
        val cleanUrl = np.trackUrl.trim()
        if (cleanUrl.isNotBlank()) {
            return "${AutoMenuCodec.PLAY_DIRECT_URL}${AutoMenuCodec.encodeTuple(cleanUrl, np.title)}"
        }
        return AutoMenuCodec.PLAY_RESUME_LAST
    }

    fun buildHistoryEntry(
        persisted: PersistedPhonePlayback,
        mediaIdOverride: String? = null,
        libraryLabel: String = "Library"
    ): ListeningHistoryEntry? {
        if (NowPlayingState.isIdleTitle(persisted.title)) return null
        val npTmp = persisted.toSeededNowPlayingState()
        val tag = deriveServiceTag(npTmp, libraryLabel = libraryLabel)
        val mType = when (persisted.source) {
            "nrk_live" -> MediaMetadata.MEDIA_TYPE_RADIO_STATION
            "storytel" -> MediaMetadata.MEDIA_TYPE_AUDIO_BOOK
            "pocket", "nrk_prog", "podcast" -> MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE
            else -> MediaMetadata.MEDIA_TYPE_MUSIC
        }
        val playableId = mediaIdOverride?.takeIf { it.isNotBlank() }
            ?: persisted.resumeMediaId.takeIf { it.isNotBlank() }
            ?: derivePlayableMediaId(npTmp)
        val sub = when {
            persisted.artist.isNotBlank() && persisted.artist != tag -> "$tag · ${persisted.artist}"
            persisted.subtitle.isNotBlank() && persisted.subtitle != tag -> "$tag · ${persisted.subtitle}"
            else -> tag
        }
        return ListeningHistoryEntry(
            entryKey = persisted.trackKey,
            mediaId = playableId,
            serviceTag = tag,
            title = persisted.title,
            subtitle = sub,
            imageUrl = persisted.artworkUrl,
            mediaType = mType,
            posSec = if (persisted.isLive) 0 else persisted.posSec,
            durationSec = if (persisted.isLive) 0 else persisted.durationSec,
            playedAtEpochMs = persisted.updatedAtEpochMs
        )
    }

    fun upsertHistory(
        existing: List<ListeningHistoryEntry>,
        incoming: ListeningHistoryEntry,
        maxEntries: Int = 30
    ): List<ListeningHistoryEntry> {
        val out = ArrayList<ListeningHistoryEntry>(minOf(existing.size + 1, maxEntries))
        out.add(incoming)
        for (item in existing) {
            if (item.entryKey == incoming.entryKey || item.mediaId == incoming.mediaId) continue
            out.add(item)
            if (out.size >= maxEntries) break
        }
        return out
    }

    fun serializePlayback(p: PersistedPhonePlayback?): String {
        if (p == null) return ""
        val tuple = AutoMenuCodec.encodeTuple(
            p.trackKey,
            p.source,
            p.title,
            p.subtitle,
            p.artist,
            p.album,
            p.badge,
            p.artworkUrl.orEmpty(),
            p.posSec.toString(),
            p.durationSec.toString(),
            if (p.isLive) "1" else "0",
            p.channel,
            p.lagSec.toString(),
            p.queueIndexZeroBased.toString(),
            p.queueTotal.toString(),
            p.trackId,
            p.trackUrl,
            p.resumeMediaId,
            p.pocketUuid,
            p.storytelBookId,
            p.updatedAtEpochMs.toString()
        )
        return "$HEADER_LAST\t$tuple"
    }

    fun deserializePlayback(raw: String?): PersistedPhonePlayback? {
        if (raw.isNullOrBlank()) return null
        val tab = raw.indexOf('\t')
        if (tab <= 0) return null
        if (raw.substring(0, tab) != HEADER_LAST) return null
        val f = AutoMenuCodec.decodeTuple(raw.substring(tab + 1).trim(), expectedMinParts = 21) ?: return null
        if (f[0].isBlank() || f[2].isBlank()) return null
        return PersistedPhonePlayback(
            trackKey = f[0],
            source = f[1],
            title = f[2],
            subtitle = f[3],
            artist = f[4],
            album = f[5],
            badge = f[6],
            artworkUrl = f[7].ifBlank { null },
            posSec = f[8].toIntOrNull() ?: 0,
            durationSec = f[9].toIntOrNull() ?: 0,
            isLive = f[10] == "1",
            channel = f[11],
            lagSec = f[12].toIntOrNull() ?: 0,
            queueIndexZeroBased = f[13].toIntOrNull() ?: -1,
            queueTotal = f[14].toIntOrNull() ?: 0,
            trackId = f[15],
            trackUrl = f[16],
            resumeMediaId = f[17],
            pocketUuid = f[18],
            storytelBookId = f[19],
            updatedAtEpochMs = f[20].toLongOrNull() ?: 0L
        )
    }

    fun serializeHistory(entries: List<ListeningHistoryEntry>): String {
        if (entries.isEmpty()) return ""
        val sb = StringBuilder()
        sb.append(HEADER_HIST).append('\n')
        for (e in entries) {
            val row = AutoMenuCodec.encodeTuple(
                e.entryKey,
                e.mediaId,
                e.serviceTag,
                e.title,
                e.subtitle,
                e.imageUrl.orEmpty(),
                e.mediaType.toString(),
                e.posSec.toString(),
                e.durationSec.toString(),
                e.playedAtEpochMs.toString()
            )
            sb.append(row).append('\n')
        }
        return sb.toString()
    }

    fun deserializeHistory(raw: String?): List<ListeningHistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        val lines = raw.lineSequence().iterator()
        if (!lines.hasNext()) return emptyList()
        if (lines.next().trim() != HEADER_HIST) return emptyList()
        val out = mutableListOf<ListeningHistoryEntry>()
        while (lines.hasNext()) {
            val line = lines.next().trim()
            if (line.isEmpty()) continue
            val f = AutoMenuCodec.decodeTuple(line, expectedMinParts = 10) ?: continue
            if (f[0].isBlank() || f[1].isBlank() || f[3].isBlank()) continue
            out.add(
                ListeningHistoryEntry(
                    entryKey = f[0],
                    mediaId = f[1],
                    serviceTag = f[2],
                    title = f[3],
                    subtitle = f[4],
                    imageUrl = f[5].ifBlank { null },
                    mediaType = f[6].toIntOrNull() ?: MediaMetadata.MEDIA_TYPE_MUSIC,
                    posSec = f[7].toIntOrNull() ?: 0,
                    durationSec = f[8].toIntOrNull() ?: 0,
                    playedAtEpochMs = f[9].toLongOrNull() ?: 0L
                )
            )
        }
        return out
    }
}

/**
 * Disk-støttet varig lagring av sist spilte økt + lyttehistorikk på tvers av alle tjenester.
 */
class PhonePlaybackPersistence(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val writeExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "TrmPlaybackPersist").apply { isDaemon = true }
    }
    private val lock = Any()

    @Volatile
    private var lastPlayback: PersistedPhonePlayback? =
        PhonePlaybackStateCodec.deserializePlayback(prefs.getString(KEY_LAST, null))

    @Volatile
    private var historyList: List<ListeningHistoryEntry> =
        PhonePlaybackStateCodec.deserializeHistory(prefs.getString(KEY_HISTORY, null))

    @Volatile
    private var lastWrittenPosSec: Int = lastPlayback?.posSec ?: -1

    @Volatile
    private var lastWrittenKey: String = lastPlayback?.trackKey.orEmpty()

    @Volatile
    private var lastWriteAtMs: Long = 0L

    fun getPersistedPlayback(): PersistedPhonePlayback? = lastPlayback

    fun getHistory(): List<ListeningHistoryEntry> = historyList

    fun toSeededNowPlayingState(): NowPlayingState? = lastPlayback?.toSeededNowPlayingState()

    fun resolveBestPocketPosSec(uuid: String, fallbackPosSec: Int, durationSec: Int): Int {
        val cleanUuid = uuid.trim()
        if (cleanUuid.isEmpty()) return fallbackPosSec
        val last = lastPlayback
        var best = fallbackPosSec
        if (last != null && last.pocketUuid == cleanUuid && last.posSec > best) {
            val finished = durationSec > 30 && last.posSec >= durationSec - 8
            if (!finished) best = last.posSec
        }
        val histHit = historyList.firstOrNull {
            it.entryKey.contains(cleanUuid) || it.mediaId.contains(AutoMenuCodec.encodeTuple(cleanUuid))
        }
        if (histHit != null && histHit.posSec > best) {
            val finished = durationSec > 30 && histHit.posSec >= durationSec - 8
            if (!finished) best = histHit.posSec
        }
        return best
    }

    fun recordSnapshot(
        incoming: NowPlayingState,
        activeMediaIdHint: String = "",
        pocketUuidHint: String = "",
        storytelBookIdHint: String = "",
        forceFlushToDisk: Boolean = false
    ): PersistedPhonePlayback? {
        val now = System.currentTimeMillis()
        val updatedPlayback: PersistedPhonePlayback
        val updatedHistory: List<ListeningHistoryEntry>
        val shouldPersist: Boolean
        synchronized(lock) {
            val merged = PhonePlaybackStateCodec.mergeSnapshotPreservingProgress(
                previous = lastPlayback,
                incoming = incoming,
                activeMediaIdHint = activeMediaIdHint,
                pocketUuidHint = pocketUuidHint,
                storytelBookIdHint = storytelBookIdHint,
                nowMs = now,
                fallbackTitle = appContext.getString(R.string.playersvc_playback_fallback)
            ) ?: return lastPlayback

            lastPlayback = merged
            updatedPlayback = merged
            val histEntry = PhonePlaybackStateCodec.buildHistoryEntry(
                persisted = merged,
                libraryLabel = appContext.getString(R.string.playersvc_tag_library)
            )
            if (histEntry != null) {
                historyList = PhonePlaybackStateCodec.upsertHistory(historyList, histEntry, maxEntries = 30)
            }
            updatedHistory = historyList

            val keyChanged = merged.trackKey != lastWrittenKey
            val posDelta = kotlin.math.abs(merged.posSec - lastWrittenPosSec)
            shouldPersist = forceFlushToDisk || keyChanged || posDelta >= 5 || (now - lastWriteAtMs >= 15_000L)
            if (shouldPersist) {
                lastWrittenKey = merged.trackKey
                lastWrittenPosSec = merged.posSec
                lastWriteAtMs = now
            }
        }
        if (shouldPersist) {
            val rawLast = PhonePlaybackStateCodec.serializePlayback(updatedPlayback)
            val rawHist = PhonePlaybackStateCodec.serializeHistory(updatedHistory)
            writeExecutor.execute {
                runCatching {
                    prefs.edit()
                        .putString(KEY_LAST, rawLast)
                        .putString(KEY_HISTORY, rawHist)
                        .commit()
                }
            }
        }
        return updatedPlayback
    }

    fun flushNow() {
        val snap: PersistedPhonePlayback?
        val hist: List<ListeningHistoryEntry>
        synchronized(lock) {
            snap = lastPlayback
            hist = historyList
        }
        val rawLast = PhonePlaybackStateCodec.serializePlayback(snap)
        val rawHist = PhonePlaybackStateCodec.serializeHistory(hist)
        writeExecutor.execute {
            runCatching {
                prefs.edit()
                    .putString(KEY_LAST, rawLast)
                    .putString(KEY_HISTORY, rawHist)
                    .commit()
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "trm_phone_playback_v1"
        private const val KEY_LAST = "last_playback"
        private const val KEY_HISTORY = "listening_history"
    }
}
