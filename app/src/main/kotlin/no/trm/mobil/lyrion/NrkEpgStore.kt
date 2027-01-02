package no.trm.mobil.lyrion

import java.util.concurrent.ConcurrentHashMap

/** Status code and body of one public HTTP GET. Network errors are thrown instead. */
internal data class PublicHttpResponse(val code: Int, val body: String)

/**
 * In-memory day schedules from NRK's public PSAPI, one entry per canonical channel id.
 *
 * The API answers a whole `/epg/{ids}` call with 404 when a single id is unknown, so a rejected group is retried
 * channel by channel and only the unknown ids are left out. The day schedule holds every programme, so "now",
 * "next" and the progress are worked out locally and the network is used only when a schedule is missing or old.
 */
internal class NrkEpgStore(
    private val httpGet: (String) -> PublicHttpResponse
) {
    private data class CachedDay(
        val date: String,
        val fetchedAtMs: Long,
        val entries: List<NrkEpgEntry>
    )

    private val days = ConcurrentHashMap<String, CachedDay>()
    private val rejectedAtMs = ConcurrentHashMap<String, Long>()

    @Volatile
    private var retryAfterMs: Long = 0L

    /** True when the channel needs no download now: fresh schedule, unknown to NRK, or waiting after a network error. */
    fun isSettled(channelId: String, nowMs: Long): Boolean {
        val id = LyrionRpcClient.canonicalNrkEpgChannelId(channelId)
        return id.isEmpty() || nowMs < retryAfterMs || !needsDownload(id, LyrionRpcClient.formatNrkEpgDate(nowMs), nowMs)
    }

    /** Downloads today's schedule for those of [channelIds] that lack a fresh one. */
    fun load(channelIds: Collection<String>, nowMs: Long) {
        if (nowMs < retryAfterMs) return
        val date = LyrionRpcClient.formatNrkEpgDate(nowMs)
        val missing = channelIds
            .map { LyrionRpcClient.canonicalNrkEpgChannelId(it) }
            .filter { it.isNotEmpty() && needsDownload(it, date, nowMs) }
            .distinct()
        for (group in missing.chunked(MAX_IDS_PER_CALL)) {
            if (!download(group, date, nowMs)) {
                retryAfterMs = nowMs + NETWORK_RETRY_MS
                return
            }
        }
    }

    /** The schedule for the day of [atMs], or an empty list when it is not downloaded. */
    fun scheduleFor(channelId: String, atMs: Long): List<NrkEpgEntry> {
        val id = LyrionRpcClient.canonicalNrkEpgChannelId(channelId)
        val day = days[id]?.takeIf { it.date == LyrionRpcClient.formatNrkEpgDate(atMs) } ?: return emptyList()
        return day.entries.map { e ->
            if (e.startEpochMs > 0L && e.endEpochMs > e.startEpochMs) {
                e.copy(isCurrent = atMs in e.startEpochMs until e.endEpochMs)
            } else {
                e
            }
        }
    }

    /** The programme on air at [atMs], without using the network. Null when the schedule is not downloaded. */
    fun liveAt(channelId: String, atMs: Long): NrkChannelLiveEpg? {
        val entries = scheduleFor(channelId, atMs)
        if (entries.isEmpty()) return null
        return LyrionRpcClient.buildNrkLiveEpg(
            LyrionRpcClient.canonicalNrkEpgChannelId(channelId),
            entries,
            atMs
        )
    }

    private fun needsDownload(id: String, date: String, nowMs: Long): Boolean {
        val rejected = rejectedAtMs[id]
        if (rejected != null && nowMs - rejected < REJECTED_RETRY_MS) return false
        val day = days[id] ?: return true
        return day.date != date || nowMs - day.fetchedAtMs >= FRESH_MS
    }

    /** Returns false when the network or the service fails, so that the caller waits before the next attempt. */
    private fun download(ids: List<String>, date: String, nowMs: Long): Boolean {
        val response = runCatching {
            httpGet("https://psapi.nrk.no/epg/${ids.joinToString(",")}?date=$date")
        }.getOrNull() ?: return false
        return when (response.code) {
            in 200..299 -> {
                val byId = LyrionRpcClient.parseNrkEpgDays(response.body, nowMs)
                for (id in ids) {
                    days[id] = CachedDay(date, nowMs, byId[id].orEmpty())
                }
                true
            }
            400, 404 -> {
                if (ids.size == 1) {
                    rejectedAtMs[ids.first()] = nowMs
                    true
                } else {
                    ids.all { download(listOf(it), date, nowMs) }
                }
            }
            else -> false
        }
    }

    companion object {
        private const val MAX_IDS_PER_CALL = 15
        private const val FRESH_MS = 20 * 60_000L
        private const val REJECTED_RETRY_MS = 6 * 60 * 60_000L
        private const val NETWORK_RETRY_MS = 30_000L
    }
}
