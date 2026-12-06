package com.askpico.pico

import com.askpico.pico.voice.VoiceStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceStateMachineTest {
    private fun machine() = VoiceStateMachine()

    @Test
    fun `hold without mic permission errors`() {
        val m = machine()
        val effects = m.onHoldStart(0L, voiceReady = true, micGranted = false)
        assertEquals(VoiceStateMachine.State.ERROR, m.snapshot.state)
        assertTrue(effects.any { it is VoiceStateMachine.Effect.ShowError })
    }

    @Test
    fun `hold without voice data shows setup`() {
        val m = machine()
        val effects = m.onHoldStart(0L, voiceReady = false, micGranted = true)
        assertEquals(VoiceStateMachine.State.NEEDS_SETUP, m.snapshot.state)
        assertTrue(effects.contains(VoiceStateMachine.Effect.ShowSetupCard))
    }

    @Test
    fun `hold then release goes listening to thinking`() {
        val m = machine()
        m.onHoldStart(0L, voiceReady = true, micGranted = true)
        assertEquals(VoiceStateMachine.State.LISTENING, m.snapshot.state)
        val effects = m.onRelease()
        assertEquals(VoiceStateMachine.State.THINKING, m.snapshot.state)
        assertTrue(effects.contains(VoiceStateMachine.Effect.StopRecognitionAndSend))
    }

    @Test
    fun `silence timeout cancels quietly`() {
        val m = machine()
        m.onHoldStart(1_000L, voiceReady = true, micGranted = true)
        assertTrue(m.silenceExpired(11_500L))
        val effects = m.onSilenceTimeout()
        assertEquals(VoiceStateMachine.State.IDLE, m.snapshot.state)
        assertTrue(effects.contains(VoiceStateMachine.Effect.CancelQuietly))
    }

    @Test
    fun `silence does not expire before ten seconds`() {
        val m = machine()
        m.onHoldStart(1_000L, voiceReady = true, micGranted = true)
        assertTrue(!m.silenceExpired(10_999L))
        assertTrue(m.silenceExpired(11_001L))
    }

    @Test
    fun `speech activity resets the silence window`() {
        val m = machine()
        m.onHoldStart(0L, voiceReady = true, micGranted = true)
        m.onSpeechActivity(5_000L)
        assertTrue(!m.silenceExpired(14_999L))
        assertTrue(m.silenceExpired(15_001L))
    }

    @Test
    fun `speech activity outside listening is a no-op`() {
        val m = machine()
        m.onSpeechActivity(5_000L)
        assertTrue(!m.silenceExpired(100_000L))
    }

    @Test
    fun `continuous speech past ten seconds never expires`() {
        val m = machine()
        m.onHoldStart(0L, voiceReady = true, micGranted = true)
        // Partials arrive every second while the user talks through a long hold.
        for (t in 1_000L..9_000L step 1_000L) {
            m.onSpeechActivity(t)
            assertTrue(!m.silenceExpired(t + 500L))
        }
    }

    @Test
    fun `restarts are bounded at two then cancel`() {
        val m = machine()
        m.onHoldStart(0L, voiceReady = true, micGranted = true)
        assertTrue(m.onRecognizerError(0L).contains(VoiceStateMachine.Effect.StartRecognition))
        assertTrue(m.onRecognizerError(0L).contains(VoiceStateMachine.Effect.StartRecognition))
        val third = m.onRecognizerError(0L)
        assertEquals(VoiceStateMachine.State.IDLE, m.snapshot.state)
        assertTrue(third.contains(VoiceStateMachine.Effect.CancelQuietly))
        assertTrue(third.none { it == VoiceStateMachine.Effect.StartRecognition })
    }

    @Test
    fun `interrupt while speaking stops in one transition`() {
        val m = machine()
        m.onHoldStart(0L, voiceReady = true, micGranted = true)
        m.onFinalTranscript()
        m.onSpeechStart()
        assertEquals(VoiceStateMachine.State.SPEAKING, m.snapshot.state)
        val effects = m.onInterrupt()
        assertEquals(VoiceStateMachine.State.IDLE, m.snapshot.state)
        assertTrue(effects.contains(VoiceStateMachine.Effect.StopSpeaking))
    }

    @Test
    fun `speech end returns to idle`() {
        val m = machine()
        m.onHoldStart(0L, voiceReady = true, micGranted = true)
        m.onFinalTranscript()
        m.onSpeechStart()
        m.onSpeechEnd()
        assertEquals(VoiceStateMachine.State.IDLE, m.snapshot.state)
    }

    @Test
    fun `backgrounding mid listening stops everything`() {
        val m = machine()
        m.onHoldStart(0L, voiceReady = true, micGranted = true)
        m.onAppBackground()
        assertEquals(VoiceStateMachine.State.IDLE, m.snapshot.state)
    }

    @Test
    fun `thinking expires after the bound`() {
        val m = machine()
        m.onHoldStart(0L, voiceReady = true, micGranted = true)
        m.onRelease()
        m.armThinking(5_000L)
        assertTrue(!m.thinkingExpired(16_999L))
        assertTrue(m.thinkingExpired(17_001L))
    }

    @Test
    fun `thinking timeout surfaces a safe error not a stuck state`() {
        val m = machine()
        m.onHoldStart(0L, voiceReady = true, micGranted = true)
        m.onRelease()
        m.armThinking(0L)
        val effects = m.onThinkingTimeout()
        assertEquals(VoiceStateMachine.State.ERROR, m.snapshot.state)
        assertTrue(effects.any { it is VoiceStateMachine.Effect.ShowError })
    }

    @Test
    fun `speech start before timeout keeps machine healthy`() {
        val m = machine()
        m.onHoldStart(0L, voiceReady = true, micGranted = true)
        m.onRelease()
        m.armThinking(0L)
        m.onSpeechStart()
        assertTrue(!m.thinkingExpired(30_000L))
        assertTrue(m.onThinkingTimeout().isEmpty())
    }

    @Test
    fun `release outside listening is a no-op`() {
        val m = machine()
        assertTrue(m.onRelease().isEmpty())
    }
}
