package org.lyrion.squeezelite

import androidx.annotation.Keep

/**
 * Konverterer Lyrions `audg`-forsterkningsverdier (0..65536) til 0..100 %.
 */
object SqueezeliteVolumeMapper {
    val LMS_VOLS = intArrayOf(
        0, 16, 18, 22, 26, 31, 36, 43, 51, 61, 72, 85, 101, 120, 142, 168, 200, 237, 281, 333,
        395, 468, 555, 658, 781, 926, 980, 1037, 1098, 1162, 1230, 1302, 1378, 1458, 1543, 1634,
        1729, 1830, 1937, 2050, 2048, 2304, 2304, 2560, 2816, 2816, 3072, 3328, 3328, 3584, 3840,
        4096, 4352, 4608, 4864, 5120, 5376, 5632, 6144, 6400, 6656, 7168, 7680, 7936, 8448, 8960,
        9472, 9984, 10752, 11264, 12032, 12544, 13312, 14080, 14848, 15872, 16640, 17664, 18688,
        19968, 20992, 22272, 23552, 24832, 26368, 27904, 29696, 31232, 33024, 35072, 37120, 39424,
        41728, 44032, 46592, 49408, 52224, 55296, 58624, 61952, 65536
    )

    fun lmsRawToPercent(left: Int, right: Int): Int {
        val avg = ((left.toLong() + right.toLong()) / 2L).coerceIn(0L, 65536L).toInt()
        if (avg <= 0) return 0
        val exactIdx = LMS_VOLS.indexOfFirst { it == avg }
        if (exactIdx >= 0) return exactIdx
        var bestIdx = 0
        var bestDiff = Int.MAX_VALUE
        for (i in LMS_VOLS.indices) {
            val diff = kotlin.math.abs(LMS_VOLS[i] - avg)
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = i
            }
        }
        return bestIdx
    }
}

/**
 * JNI-bro mot native `libsqueezelite.so` (CDrummond/squeezelite android-grenen).
 * Alle 6 C->JVM-callbacks må beholde eksakt navn, signatur og `@Keep`.
 * Skal kun kjøres i den isolerte `:squeezelite`-prosessen.
 */
class Library(private val listener: Listener) {

    interface Listener {
        fun onConnectionStateChanged(address: String)
        fun onInitialOutputReady()
        fun onPoweredOff()
        fun onPlaybackStateChanged(playing: Boolean)
        fun onVolumeChanged(percent: Int)
        fun onStreamCut(bytes: Long)
        fun onNativeLog(message: String)
    }

    val isNativeLoaded: Boolean = try {
        System.loadLibrary("squeezelite")
        true
    } catch (t: Throwable) {
        listener.onNativeLog("Klarte ikke laste libsqueezelite.so: ${t.message ?: t.javaClass.simpleName}")
        false
    }

    @Volatile
    private var thread: Thread? = null

    @Volatile
    private var playing: Boolean = false

    private var isInitialPower: Boolean = true

    @Synchronized
    fun startEngine(
        lmsHost: String = "127.0.0.1",
        mac: String,
        name: String,
        mobileNetwork: Boolean
    ): Boolean {
        if (!isNativeLoaded || thread != null) return false
        isInitialPower = true
        playing = false
        val t = Thread({
            start(
                lmsHost,
                mac,
                name,
                STREAM_IDLE_TIMEOUT_MS,
                1, // fixedVolume = 1 (AAudio kjører uten intern PCM-demping; volum styres av Android)
                0, // logging = LOG_ERROR
                if (mobileNetwork) 1 else 0,
                DEFAULT_STREAM_BUFFER_MB,
                DEFAULT_LOOKAHEAD_MAX_MB,
                0  // bruk AAudio (SHARED + POWER_SAVING + ALLOW_CAPTURE_BY_ALL)
            )
        }, "SqueezeliteNative")
        thread = t
        t.start()
        return true
    }

    @Synchronized
    fun stopEngine() {
        val t = thread ?: return
        if (isNativeLoaded) {
            runCatching { stop() }
        }
        try {
            t.join(700L)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        runCatching { t.interrupt() }
        thread = null
        playing = false
    }

    fun stopOutputImmediately(): Boolean {
        if (!isNativeLoaded || thread == null) return false
        return runCatching { stopOutputNow() }.getOrDefault(false)
    }

    fun isPlaying(): Boolean = playing

    @Keep
    @Synchronized
    fun outputChanged(spdif: Int, dac: Int) {
        if (spdif == 0 && dac == 0) {
            if (isInitialPower) {
                listener.onInitialOutputReady()
            } else {
                listener.onPoweredOff()
            }
        }
        isInitialPower = false
    }

    @Keep
    @Synchronized
    fun volumeChanged(left: Int, right: Int) {
        listener.onVolumeChanged(SqueezeliteVolumeMapper.lmsRawToPercent(left, right))
    }

    @Keep
    fun playbackStateChanged(playing: Boolean) {
        this.playing = playing
        listener.onPlaybackStateChanged(playing)
    }

    @Keep
    fun nativeLog(message: String) {
        listener.onNativeLog(message)
    }

    @Keep
    fun streamCut(bytes: Long) {
        listener.onStreamCut(bytes)
    }

    @Keep
    @Synchronized
    fun connectionStateChanged(address: String) {
        listener.onConnectionStateChanged(address)
    }

    private external fun start(
        lms: String,
        mac: String,
        name: String,
        idleTimeout: Int,
        fixedVolume: Int,
        logging: Int,
        mobileNetwork: Int,
        streamBuffer: Int,
        lookaheadMax: Int,
        openSlEs: Int
    )

    private external fun stop()

    private external fun stopOutputNow(): Boolean

    companion object {
        private const val STREAM_IDLE_TIMEOUT_MS = 1000
        private const val DEFAULT_STREAM_BUFFER_MB = 4
        private const val DEFAULT_LOOKAHEAD_MAX_MB = 32
    }
}
