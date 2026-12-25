package no.trm.mobil.player

import android.view.KeyEvent

/**
 * Skiller et trykk på «spill» fra kommandoen mange biler og høyttalere sender av seg selv når de kobler til.
 *
 * Bluetooth sender nøyaktig samme tast (`KEYCODE_MEDIA_PLAY`) i begge tilfeller, så bare tidspunktet kan
 * skille dem. Et ekte trykk på bilens spillknapp de første sekundene etter tilkobling blir derfor også ignorert.
 * Av/på-tasten på kablede hodetelefoner (`HEADSETHOOK`, `PLAY_PAUSE`) sendes bare ved trykk og slipper alltid gjennom.
 */
object BluetoothAutoPlayPolicy {
    const val AFTER_CONNECT_MS = 10_000L

    /** Når appen ikke kjørte, er tidspunktet for tilkoblingen ukjent, og oppstarten av appen brukes i stedet. */
    const val AFTER_COLD_START_MS = 4_000L

    fun isLikelyAutomaticPlay(
        keyCode: Int,
        fromBluetoothStack: Boolean,
        hasBluetoothOutput: Boolean,
        msSinceBluetoothConnected: Long?
    ): Boolean {
        if (keyCode != KeyEvent.KEYCODE_MEDIA_PLAY) return false
        // Kommandoen kan komme før lydutgangen er klar
        if (fromBluetoothStack && !hasBluetoothOutput) return true
        return msSinceBluetoothConnected != null && msSinceBluetoothConnected in 0L until AFTER_CONNECT_MS
    }

    /**
     * Ørepropper eller høyttaler som kobler til mens appen ligger i bakgrunnen, skal ikke starte lyd-bakgrunnsprosessen
     * og holde forbindelsen til Lyrion åpen. «Spill» starter den ved behov.
     */
    fun shouldPrewarmEngine(appInForeground: Boolean, carMode: Boolean): Boolean = appInForeground || carMode

    fun isLikelyAutomaticPlayOnColdStart(keyCode: Int, msSinceProcessStart: Long): Boolean =
        keyCode == KeyEvent.KEYCODE_MEDIA_PLAY && msSinceProcessStart in 0L until AFTER_COLD_START_MS
}
