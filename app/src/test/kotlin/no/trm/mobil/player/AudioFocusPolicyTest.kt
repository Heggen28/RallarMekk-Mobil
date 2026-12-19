package no.trm.mobil.player

import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFocusPolicyTest {

    @Test
    fun `permanent focus loss pauses and never resumes`() {
        val policy = AudioFocusPolicyState()
        val r1 = policy.onFocusChange(AudioManager.AUDIOFOCUS_LOSS, isInCall = false)
        assertTrue(r1 is AudioFocusPolicyState.Reaction.PauseImmediate)
        assertFalse(policy.pausedByTransientLoss)

        val r2 = policy.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, isInCall = false)
        assertEquals(AudioFocusPolicyState.Reaction.NoOp, r2)
    }

    @Test
    fun `transient loss resumes only when not caused by phone call`() {
        val policy = AudioFocusPolicyState()
        val r1 = policy.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, isInCall = false)
        assertEquals(AudioFocusPolicyState.Reaction.PauseImmediate(blockedByCall = false), r1)

        val r2 = policy.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, isInCall = false)
        assertEquals(AudioFocusPolicyState.Reaction.ResumeAllowed, r2)
    }

    @Test
    fun `phone call blocks auto-resume after hangup`() {
        val policy = AudioFocusPolicyState()
        val r1 = policy.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, isInCall = true)
        assertEquals(AudioFocusPolicyState.Reaction.PauseImmediate(blockedByCall = true), r1)

        val r2 = policy.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, isInCall = false)
        assertEquals(AudioFocusPolicyState.Reaction.NoOp, r2)
    }

    @Test
    fun `duck stays no-op when handled by OS mixer`() {
        val policy = AudioFocusPolicyState()
        val r = policy.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, isInCall = false)
        assertEquals(AudioFocusPolicyState.Reaction.NoOp, r)
    }
}
