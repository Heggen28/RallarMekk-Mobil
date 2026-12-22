package no.trm.mobil.lyrion

import android.content.Context
import android.content.SharedPreferences

/**
 * Husker om Lyrion-serveren har Storytel, slik at faner og fliser er klare fra lokalt minne
 * ved kaldstart, før tunnelen er oppe.
 *
 * Den lagrede verdien endres bare når serveren faktisk svarer. Dårlig dekning fjerner aldri Storytel.
 */
class StorytelSupport(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val isAvailable: Boolean
        get() = prefs.getBoolean(KEY_AVAILABLE, false)

    /** Spør serveren og lagrer svaret. Returnerer lagret verdi, også når serveren ikke svarer. */
    fun refresh(rpc: LyrionRpcClient): Boolean {
        val answer = runCatching { rpc.fetchStorytelSupport() }.getOrNull()
        val next = nextValue(isAvailable, answer)
        if (!prefs.contains(KEY_AVAILABLE) && answer != null || next != isAvailable) {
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
        const val KEY_AVAILABLE = "har_storytel"

        /** Tolker `_can` fra `["can","trm","st_books","?"]`. Ukjent svar gir null. */
        fun parseCan(raw: Any?): Boolean? = when (raw?.toString()?.trim()) {
            "1", "true" -> true
            "0", "false" -> false
            else -> null
        }

        fun nextValue(saved: Boolean, answer: Boolean?): Boolean = answer ?: saved
    }
}
