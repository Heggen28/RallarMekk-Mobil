package no.trm.mobil.player

/**
 * Lettvekts Messenger-IPC-protokoll mellom hovedprosessen (`TrmPlayerService`)
 * og den isolerte lyd-bakgrunnsprosessen (`:squeezelite` / `SqueezeliteProcessService`).
 */
object SqueezeliteIpc {
    // Klient -> `:squeezelite`
    const val MSG_REGISTER_CLIENT = 1
    const val MSG_START_ENGINE = 2
    const val MSG_STOP_ENGINE = 3
    const val MSG_STOP_OUTPUT_NOW = 4

    // `:squeezelite` -> Klient
    const val EVENT_CONNECTION_STATE = 101
    const val EVENT_INITIAL_OUTPUT_READY = 102
    const val EVENT_POWERED_OFF = 103
    const val EVENT_PLAYBACK_STATE = 104
    const val EVENT_VOLUME_CHANGED = 105
    const val EVENT_STREAM_CUT = 106
    const val EVENT_NATIVE_LOG = 107
    const val EVENT_LOAD_FAILED = 108

    const val KEY_MAC = "mac"
    const val KEY_NAME = "name"
    const val KEY_MOBILE_NETWORK = "mobile_network"
    const val KEY_ADDRESS = "address"
    const val KEY_PLAYING = "playing"
    const val KEY_VOLUME_PERCENT = "volume_percent"
    const val KEY_BYTES = "bytes"
    const val KEY_MESSAGE = "message"
}
