package no.trm.mobil.player

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import no.trm.mobil.R
import org.lyrion.squeezelite.Library
import kotlin.system.exitProcess

/**
 * Isolert lyd-bakgrunnsprosess (`android:process=":squeezelite"`).
 * Holder `libsqueezelite.so` (C-globale buffere + `segv_handler`) helt adskilt
 * fra hovedprosessens `LocalRouter`, `SshTunnelManager` og UI.
 */
class SqueezeliteProcessService : Service(), Library.Listener {

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var replyMessenger: Messenger? = null

    @Volatile
    private var library: Library? = null

    @Volatile
    private var stopping = false

    private val incomingHandler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            when (msg.what) {
                SqueezeliteIpc.MSG_REGISTER_CLIENT -> {
                    replyMessenger = msg.replyTo
                }

                SqueezeliteIpc.MSG_START_ENGINE -> {
                    if (msg.replyTo != null) {
                        replyMessenger = msg.replyTo
                    }
                    val data = msg.data
                    val mac = data.getString(SqueezeliteIpc.KEY_MAC).orEmpty()
                    val name = data.getString(SqueezeliteIpc.KEY_NAME).orEmpty().ifBlank { "RallarMekk Mobil" }
                    val mobile = data.getBoolean(SqueezeliteIpc.KEY_MOBILE_NETWORK, false)
                    startNativeEngine(mac, name, mobile)
                }

                SqueezeliteIpc.MSG_STOP_OUTPUT_NOW -> {
                    library?.stopOutputImmediately()
                }

                SqueezeliteIpc.MSG_STOP_ENGINE -> {
                    shutdownAndExit()
                }

                else -> super.handleMessage(msg)
            }
        }
    }

    private val messenger = Messenger(incomingHandler)

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        library?.stopEngine()
        library = null
        super.onDestroy()
    }

    private fun startNativeEngine(mac: String, name: String, mobileNetwork: Boolean) {
        if (stopping || mac.isBlank()) return
        val existing = library
        if (existing != null) return

        val lib = Library(this)
        if (!lib.isNativeLoaded) {
            sendEvent(SqueezeliteIpc.EVENT_LOAD_FAILED) {
                putString(SqueezeliteIpc.KEY_MESSAGE, getString(R.string.playersvc_error_load_native_engine))
            }
            return
        }
        library = lib
        val started = lib.startEngine(
            lmsHost = "127.0.0.1",
            mac = mac,
            name = name,
            mobileNetwork = mobileNetwork
        )
        if (!started) {
            sendEvent(SqueezeliteIpc.EVENT_LOAD_FAILED) {
                putString(SqueezeliteIpc.KEY_MESSAGE, getString(R.string.playersvc_error_start_thread))
            }
        }
    }

    private fun shutdownAndExit() {
        if (stopping) return
        stopping = true
        val lib = library
        library = null
        Thread({
            lib?.stopEngine()
            mainHandler.post {
                stopSelf()
                mainHandler.postDelayed({
                    exitProcess(0)
                }, 200L)
            }
        }, "SqueezeliteStop").start()
    }

    override fun onConnectionStateChanged(address: String) {
        sendEvent(SqueezeliteIpc.EVENT_CONNECTION_STATE) {
            putString(SqueezeliteIpc.KEY_ADDRESS, address)
        }
    }

    override fun onInitialOutputReady() {
        sendEvent(SqueezeliteIpc.EVENT_INITIAL_OUTPUT_READY)
    }

    override fun onPoweredOff() {
        sendEvent(SqueezeliteIpc.EVENT_POWERED_OFF)
    }

    override fun onPlaybackStateChanged(playing: Boolean) {
        sendEvent(SqueezeliteIpc.EVENT_PLAYBACK_STATE) {
            putBoolean(SqueezeliteIpc.KEY_PLAYING, playing)
        }
    }

    override fun onVolumeChanged(percent: Int) {
        sendEvent(SqueezeliteIpc.EVENT_VOLUME_CHANGED) {
            putInt(SqueezeliteIpc.KEY_VOLUME_PERCENT, percent)
        }
    }

    override fun onStreamCut(bytes: Long) {
        sendEvent(SqueezeliteIpc.EVENT_STREAM_CUT) {
            putLong(SqueezeliteIpc.KEY_BYTES, bytes)
        }
    }

    override fun onNativeLog(message: String) {
        sendEvent(SqueezeliteIpc.EVENT_NATIVE_LOG) {
            putString(SqueezeliteIpc.KEY_MESSAGE, message)
        }
    }

    private fun sendEvent(what: Int, fill: Bundle.() -> Unit = {}) {
        val target = replyMessenger ?: return
        val msg = Message.obtain(null, what).apply {
            data = Bundle().apply(fill)
        }
        runCatching { target.send(msg) }
    }
}
