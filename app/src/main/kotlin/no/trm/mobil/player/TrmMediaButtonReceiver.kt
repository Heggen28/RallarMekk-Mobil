package no.trm.mobil.player

import android.content.Intent
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.content.IntentCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver

/**
 * Tar imot «spill» når spillertjenesten ikke kjører. Kommandoen må stoppes her og ikke i tjenesten,
 * fordi Android krasjer en tjeneste som startes i forgrunnen uten å spille.
 */
@OptIn(UnstableApi::class)
class TrmMediaButtonReceiver : MediaButtonReceiver() {
    override fun shouldStartForegroundService(intent: Intent): Boolean {
        val key = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            ?: return true
        val msSinceProcessStart = SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()
        val automatic = BluetoothAutoPlayPolicy.isLikelyAutomaticPlayOnColdStart(key.keyCode, msSinceProcessStart) ||
            BluetoothAutoPlayPolicy.isLikelyAutomaticPlay(
                keyCode = key.keyCode,
                fromBluetoothStack = false,
                hasBluetoothOutput = true,
                msSinceBluetoothConnected = PhonePlayerController.msSinceBluetoothConnected()
            )
        if (automatic) {
            Log.i("TrmAuto", "Ignorerer automatisk «spill» fra Bluetooth mens spilleren er av")
        }
        return !automatic
    }
}
