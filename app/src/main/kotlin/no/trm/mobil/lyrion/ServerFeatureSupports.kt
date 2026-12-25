package no.trm.mobil.lyrion

import android.content.Context
import android.content.SharedPreferences

/**
 * Husker om Lyrion-serveren har Roon Listen Later-broen og/eller TIDAL-album i biblioteket.
 * Samme klebrige oppførsel som [StorytelSupport]: midlertidig nettverksbrudd (null-svar)
 * fjerner aldri et oppsett som allerede er bekreftet, mens brukere uten Roon/TIDAL slipper
 * tomme standardfiltre og døde Listen Later-fliser.
 */
class ListenLaterSupport(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val isAvailable: Boolean
        get() = prefs.getBoolean(KEY_AVAILABLE, false)

    fun refresh(rpc: LyrionRpcClient): Boolean {
        val answer = runCatching { rpc.fetchListenLaterSupport() }.getOrNull()
        val next = StorytelSupport.nextValue(isAvailable, answer)
        if ((!prefs.contains(KEY_AVAILABLE) && answer != null) || next != isAvailable) {
            prefs.edit().putBoolean(KEY_AVAILABLE, next).apply()
        }
        return next
    }

    fun addListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun removeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun clear() {
        prefs.edit().remove(KEY_AVAILABLE).apply()
    }

    companion object {
        private const val PREFS_NAME = "trm_server_features"
        const val KEY_AVAILABLE = "har_listen_later"
    }
}

class TidalLibrarySupport(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val hasInitializedValue: Boolean
        get() = prefs.contains(KEY_AVAILABLE)

    val isAvailable: Boolean
        get() = prefs.getBoolean(KEY_AVAILABLE, false)

    fun refresh(rpc: LyrionRpcClient): Boolean {
        val answer = runCatching { rpc.fetchTidalLibrarySupport() }.getOrNull()
        val next = StorytelSupport.nextValue(isAvailable, answer)
        if ((!prefs.contains(KEY_AVAILABLE) && answer != null) || next != isAvailable) {
            prefs.edit().putBoolean(KEY_AVAILABLE, next).apply()
        }
        return next
    }

    fun addListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun removeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun clear() {
        prefs.edit().remove(KEY_AVAILABLE).apply()
    }

    companion object {
        private const val PREFS_NAME = "trm_server_features"
        const val KEY_AVAILABLE = "har_tidal_bibliotek"
    }
}

/**
 * Sticky capability cache for Pocket Casts Explore/Search/Discover server RPCs (`trm pc_search`).
 * Network errors (null response) never clear an already-confirmed capability.
 */
class PocketCastsExploreSupport(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val isAvailable: Boolean
        get() = prefs.getBoolean(KEY_AVAILABLE, false)

    fun refresh(rpc: LyrionRpcClient): Boolean {
        val answer = runCatching { rpc.fetchPocketCastsExploreSupport() }.getOrNull()
        val next = StorytelSupport.nextValue(isAvailable, answer)
        if ((!prefs.contains(KEY_AVAILABLE) && answer != null) || next != isAvailable) {
            prefs.edit().putBoolean(KEY_AVAILABLE, next).apply()
        }
        return next
    }

    fun addListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun removeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun clear() {
        prefs.edit().remove(KEY_AVAILABLE).apply()
    }

    companion object {
        private const val PREFS_NAME = "trm_server_features"
        const val KEY_AVAILABLE = "har_pocketcasts_explore"
    }
}

/**
 * Sticky capability cache for Pocket Casts Del 2 episode/Up Next action RPCs (`trm pc_ep_state`).
 * Network errors (null response) never clear an already-confirmed capability.
 */
class PocketCastsActionsSupport(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val isAvailable: Boolean
        get() = prefs.getBoolean(KEY_AVAILABLE, false)

    fun refresh(rpc: LyrionRpcClient): Boolean {
        val answer = runCatching { rpc.fetchPocketCastsActionsSupport() }.getOrNull()
        val next = StorytelSupport.nextValue(isAvailable, answer)
        if ((!prefs.contains(KEY_AVAILABLE) && answer != null) || next != isAvailable) {
            prefs.edit().putBoolean(KEY_AVAILABLE, next).apply()
        }
        return next
    }

    fun addListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun removeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun clear() {
        prefs.edit().remove(KEY_AVAILABLE).apply()
    }

    companion object {
        private const val PREFS_NAME = "trm_server_features"
        const val KEY_AVAILABLE = "har_pocketcasts_del2"
    }
}

/**
 * Sticky capability cache for Pocket Casts Del 3 library RPCs (`trm pc_playlists`).
 * Network errors (null response) never clear an already-confirmed capability.
 */
class PocketCastsLibrarySupport(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val isAvailable: Boolean
        get() = prefs.getBoolean(KEY_AVAILABLE, false)

    fun refresh(rpc: LyrionRpcClient): Boolean {
        val answer = runCatching { rpc.fetchPocketCastsLibrarySupport() }.getOrNull()
        val next = StorytelSupport.nextValue(isAvailable, answer)
        if ((!prefs.contains(KEY_AVAILABLE) && answer != null) || next != isAvailable) {
            prefs.edit().putBoolean(KEY_AVAILABLE, next).apply()
        }
        return next
    }

    fun addListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun removeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun clear() {
        prefs.edit().remove(KEY_AVAILABLE).apply()
    }

    companion object {
        private const val PREFS_NAME = "trm_server_features"
        const val KEY_AVAILABLE = "har_pocket_bibliotek"
    }
}
