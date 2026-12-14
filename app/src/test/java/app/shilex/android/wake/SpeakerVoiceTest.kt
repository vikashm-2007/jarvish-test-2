package app.shilex.android.wake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SpeakerVoiceTest {
    /**
     * Synthesizes a voiced vowel-like signal with a fundamental frequency [f0Hz] and
     * three vocal-tract formant resonances so different speakers have realistic F0 & MFCC differences.
     */
    private fun synthSpeaker(
        f0Hz: Double,
        formantsHz: DoubleArray,
        durationMs: Int = 1200,
        amplitude: Double = 6000.0,
        phaseShift: Double = 0.0,
    ): ShortArray {
        val total = SpeakerBiometrics.SAMPLE_RATE * durationMs / 1000
        return ShortArray(total) { i ->
            val t = i.toDouble() / SpeakerBiometrics.SAMPLE_RATE
            // Smooth speech amplitude envelope so VAD sees speech vs brief pauses
            val env = 0.65 + 0.35 * sin(2.0 * PI * 3.0 * t + phaseShift)
            var sum = 0.0
            for (h in 1..24) {
                val freq = f0Hz * h
                if (freq > 7500.0) break
                var weight = 0.25 / h
                for (f in formantsHz) {
                    val diff = (freq - f) / 140.0
                    weight += exp(-0.5 * diff * diff)
                }
                sum += weight * sin(2.0 * PI * freq * t + phaseShift * h)
            }
            (sum * env * amplitude * 0.25).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun shortsToPcm16Le(shorts: ShortArray): ByteArray {
        val out = ByteArray(shorts.size * 2)
        shorts.forEachIndexed { i, s ->
            val v = s.toInt()
            out[i * 2] = (v and 0xFF).toByte()
            out[i * 2 + 1] = ((v ushr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun ownerProfile(): SpeakerProfile {
        val formants = doubleArrayOf(480.0, 1380.0, 2450.0)
        val samples = (0 until 5).map { idx ->
            val pcm = synthSpeaker(
                f0Hz = 118.0 + idx * 1.5,
                formantsHz = formants,
                durationMs = 1100,
                amplitude = 5500.0 + idx * 400.0,
                phaseShift = idx * 0.3,
            )
            SpeakerBiometrics.extract(pcm)!!
        }
        return SpeakerProfile.create(samples)
    }

    @Test
    fun ownerMatchesEvenAtDifferentVolumeWhileOtherSpeakerIsRejected() {
        val profile = ownerProfile()

        // Same speaker speaking softer than enrollment
        val ownerQuiet = synthSpeaker(
            f0Hz = 121.0,
            formantsHz = doubleArrayOf(485.0, 1390.0, 2460.0),
            durationMs = 1000,
            amplitude = 2600.0,
            phaseShift = 0.7,
        )
        val ownerResult = SpeakerBiometrics.verify(ownerQuiet, profile, forWake = true)
        assertTrue("Expected owner to match, got $ownerResult", ownerResult.matched)

        // Different speaker (higher pitch + shifted vocal tract formants)
        val intruder = synthSpeaker(
            f0Hz = 225.0,
            formantsHz = doubleArrayOf(720.0, 2050.0, 3150.0),
            durationMs = 1000,
            amplitude = 6500.0,
            phaseShift = 0.2,
        )
        val wakeIntruder = SpeakerBiometrics.verify(intruder, profile, forWake = true)
        assertFalse("Expected intruder to be rejected on wake, got $wakeIntruder", wakeIntruder.matched)

        val sessionIntruder = SpeakerBiometrics.verify(intruder, profile, forWake = false)
        assertFalse("Expected intruder to be rejected in session, got $sessionIntruder", sessionIntruder.matched)
    }

    @Test
    fun silenceNeverWakesWhenVoiceLockActive() {
        val profile = ownerProfile()
        val silence = ShortArray(SpeakerBiometrics.SAMPLE_RATE) { 0 }
        val result = SpeakerBiometrics.verify(silence, profile, forWake = true)
        assertFalse(result.matched)
    }

    @Test
    fun sessionVoiceGateBuffersOnsetForOwnerAndDropsIntruderUntilSilence() {
        val profile = ownerProfile()
        val gate = SessionVoiceGate(
            enabled = { true },
            profile = { profile },
            strict = { false },
        )

        val chunkSamples = 1600 // 100 ms
        val intruderPcm = synthSpeaker(
            f0Hz = 230.0,
            formantsHz = doubleArrayOf(740.0, 2100.0, 3200.0),
            durationMs = 800,
            amplitude = 6000.0,
        )
        // First 4 chunks held during verification
        for (i in 0 until 4) {
            val bytes = shortsToPcm16Le(intruderPcm.copyOfRange(i * chunkSamples, (i + 1) * chunkSamples))
            assertTrue(gate.onChunk(bytes, level = 1500, speechThreshold = 200) is SessionVoiceGate.Action.Hold)
        }
        // 5th chunk triggers rejection -> Drop
        val fifthIntruder = shortsToPcm16Le(intruderPcm.copyOfRange(4 * chunkSamples, 5 * chunkSamples))
        assertTrue(gate.onChunk(fifthIntruder, level = 1500, speechThreshold = 200) is SessionVoiceGate.Action.Drop)

        // Subsequent intruder chunk stays dropped
        val sixthIntruder = shortsToPcm16Le(intruderPcm.copyOfRange(5 * chunkSamples, 6 * chunkSamples))
        assertTrue(gate.onChunk(sixthIntruder, level = 1500, speechThreshold = 200) is SessionVoiceGate.Action.Drop)

        // 700 ms of silence resets gate back to Idle
        val quietBytes = ByteArray(chunkSamples * 2)
        repeat(7) {
            gate.onChunk(quietBytes, level = 10, speechThreshold = 200)
        }

        // Now owner speaks: holds 4 chunks, then flushes all 5 chunks on the 5th!
        val ownerPcm = synthSpeaker(
            f0Hz = 120.0,
            formantsHz = doubleArrayOf(480.0, 1380.0, 2450.0),
            durationMs = 700,
            amplitude = 5800.0,
        )
        for (i in 0 until 4) {
            val bytes = shortsToPcm16Le(ownerPcm.copyOfRange(i * chunkSamples, (i + 1) * chunkSamples))
            assertTrue(gate.onChunk(bytes, level = 1500, speechThreshold = 200) is SessionVoiceGate.Action.Hold)
        }
        val fifthOwner = shortsToPcm16Le(ownerPcm.copyOfRange(4 * chunkSamples, 5 * chunkSamples))
        val pass = gate.onChunk(fifthOwner, level = 1500, speechThreshold = 200)
        assertTrue("Expected owner speech to pass, got $pass", pass is SessionVoiceGate.Action.Pass)
        assertEquals(5, (pass as SessionVoiceGate.Action.Pass).chunks.size)
    }

    @Test
    fun pcm16LeRoundTripMatchesOriginalShorts() {
        val original = shortArrayOf(0, 1234, -5678, Short.MAX_VALUE, Short.MIN_VALUE)
        val decoded = pcm16LeToShorts(shortsToPcm16Le(original))
        assertNotNull(decoded)
        assertEquals(original.toList(), decoded.toList())
    }
}
