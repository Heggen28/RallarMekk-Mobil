package no.trm.mobil.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

/**
 * Ren, JVM-testbar tilstandsmaskin for AudioFocus (samtale, Teams, meldingsvarsel).
 * Hindrer uønsket auto-gjenopptakelse etter telefonsamtale (`MODE_IN_CALL` / `MODE_IN_COMMUNICATION`).
 */
class AudioFocusPolicyState {

    sealed interface Reaction {
        data object NoOp : Reaction
        data class PauseImmediate(val blockedByCall: Boolean) : Reaction
        data object ResumeAllowed : Reaction
    }

    var pausedByTransientLoss: Boolean = false
        private set
    var blockedByCall: Boolean = false
        private set

    fun onFocusChange(focusChange: Int, isInCall: Boolean): Reaction {
        return when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                val shouldResume = pausedByTransientLoss && !blockedByCall && !isInCall
                pausedByTransientLoss = false
                blockedByCall = false
                if (shouldResume) Reaction.ResumeAllowed else Reaction.NoOp
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                pausedByTransientLoss = false
                blockedByCall = false
                Reaction.PauseImmediate(blockedByCall = false)
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                pausedByTransientLoss = true
                blockedByCall = isInCall
                Reaction.PauseImmediate(blockedByCall = isInCall)
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                Reaction.NoOp
            }

            else -> Reaction.NoOp
        }
    }

    fun reset() {
        pausedByTransientLoss = false
        blockedByCall = false
    }
}

class PlayerAudioFocusHelper(
    context: Context,
    private val onPauseImmediate: (keepFocusForTransientResume: Boolean) -> Unit,
    private val onResumeAllowed: () -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val policy = AudioFocusPolicyState()
    private var hasFocus = false

    private val listener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        val mode = audioManager.mode
        val inCall = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION
        when (policy.onFocusChange(focusChange, inCall)) {
            is AudioFocusPolicyState.Reaction.PauseImmediate -> {
                onPauseImmediate(policy.pausedByTransientLoss && !policy.blockedByCall)
            }
            AudioFocusPolicyState.Reaction.ResumeAllowed -> onResumeAllowed()
            AudioFocusPolicyState.Reaction.NoOp -> Unit
        }
    }

    private val focusRequest: AudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
        .setWillPauseWhenDucked(false)
        .setOnAudioFocusChangeListener(listener)
        .build()

    @Synchronized
    fun requestFocus(): Boolean {
        // While another app borrows the sound we must ask again, otherwise both would play at once
        if (hasFocus && !policy.pausedByTransientLoss) return true
        policy.reset()
        val res = audioManager.requestAudioFocus(focusRequest)
        hasFocus = (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        return hasFocus
    }

    @Synchronized
    fun abandonFocus() {
        policy.reset()
        if (hasFocus) {
            runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
            hasFocus = false
        }
    }
}
