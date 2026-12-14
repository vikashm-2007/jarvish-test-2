package app.shilex.android.wake

import android.content.Context
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin on-phone speaker voiceprint extractor & verifier (MFCC timbre + voiced pitch F0).
 * Works on 16 kHz mono PCM without external native models or cloud calls; voiceprints stay in
 * private app storage only and can be deleted anytime.
 */
object SpeakerBiometrics {
    const val SAMPLE_RATE = 16_000
    const val REQUIRED_SAMPLES = 5
    private const val FRAME_SAMPLES = 400 // 25 ms
    private const val HOP_SAMPLES = 160 // 10 ms
    private const val FFT_SIZE = 512
    private const val SPECTRUM_BINS = FFT_SIZE / 2 + 1 // 257
    private const val MEL_BANDS = 26
    private const val MFCC_COUNT = 16 // coeffs 1..16 (drops c0 energy for volume invariance)
    const val FEATURE_DIM = MFCC_COUNT * 2 // 16 means + 16 weighted stds
    private const val MIN_ACTIVE_FRAMES = 16 // ~160 ms of active speech
    private const val PRE_EMPHASIS = 0.97f
    private const val MIN_RMS = 18.0

    private const val MIN_PITCH_LAG = 42 // ~381 Hz
    private const val MAX_PITCH_LAG = 228 // ~70 Hz
    private const val MIN_VOICED_CORR = 0.48f

    data class Sample(
        val vector: FloatArray,
        val pitchHz: Float,
        val activeFrames: Int,
    )

    data class MatchResult(
        val matched: Boolean,
        val score: Float,
        val threshold: Float,
        val pitchOk: Boolean,
        val reason: String,
    )

    private val hannWindow: FloatArray by lazy {
        FloatArray(FRAME_SAMPLES) { i ->
            (0.5 - 0.5 * cos(2.0 * PI * i / (FRAME_SAMPLES - 1))).toFloat()
        }
    }

    private val melFilters: Array<FloatArray> by lazy { buildMelFilterbank() }

    private val dctMatrix: Array<FloatArray> by lazy {
        Array(MFCC_COUNT) { k ->
            val coeffIdx = k + 1 // skip c0
            val scale = sqrt(2.0 / MEL_BANDS).toFloat()
            FloatArray(MEL_BANDS) { m ->
                (scale * cos(PI * coeffIdx * (m + 0.5) / MEL_BANDS)).toFloat()
            }
        }
    }

    /** Extracts a speaker timbre + pitch signature from active speech frames in [pcm]. */
    fun extract(pcm: ShortArray, fromSample: Int = 0, toSample: Int = pcm.size): Sample? {
        val start = fromSample.coerceIn(0, pcm.size)
        val end = toSample.coerceIn(start, pcm.size)
        if (end - start < FRAME_SAMPLES + (MIN_ACTIVE_FRAMES - 1) * HOP_SAMPLES) return null

        val frameStarts = mutableListOf<Int>()
        val frameRms = mutableListOf<Double>()
        var pos = start
        while (pos + FRAME_SAMPLES <= end) {
            frameStarts += pos
            frameRms += rms(pcm, pos, FRAME_SAMPLES)
            pos += HOP_SAMPLES
        }
        if (frameStarts.size < MIN_ACTIVE_FRAMES) return null

        val sortedRms = frameRms.sorted()
        val noiseFloor = sortedRms[(sortedRms.size * 0.20).toInt()]
        val peakRms = sortedRms.last()
        val floorGate = if (noiseFloor < peakRms * 0.30) noiseFloor * 1.9 else 0.0
        val gate = maxOf(floorGate, peakRms * 0.15, MIN_RMS)

        val activeIndices = frameStarts.indices.filter { frameRms[it] >= gate }
        if (activeIndices.size < MIN_ACTIVE_FRAMES) return null

        val mfccSum = DoubleArray(MFCC_COUNT)
        val mfccSqSum = DoubleArray(MFCC_COUNT)
        val pitches = mutableListOf<Float>()

        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)
        val power = FloatArray(SPECTRUM_BINS)
        val logMel = FloatArray(MEL_BANDS)

        for (idx in activeIndices) {
            val offset = frameStarts[idx]
            computeFrameMfcc(pcm, offset, real, imag, power, logMel)?.let { mfcc ->
                for (c in 0 until MFCC_COUNT) {
                    val v = mfcc[c].toDouble()
                    mfccSum[c] += v
                    mfccSqSum[c] += v * v
                }
            }
            estimateFramePitch(pcm, offset)?.let { pitches += it }
        }

        val count = activeIndices.size.toDouble()
        val rawFeature = FloatArray(FEATURE_DIM)
        for (c in 0 until MFCC_COUNT) {
            val mean = mfccSum[c] / count
            val variance = (mfccSqSum[c] / count - mean * mean).coerceAtLeast(0.0)
            rawFeature[c] = mean.toFloat()
            rawFeature[MFCC_COUNT + c] = (sqrt(variance) * 0.50).toFloat()
        }
        val unitVec = unit(rawFeature) ?: return null
        val medianPitch = if (pitches.size >= 4) {
            pitches.sorted()[pitches.size / 2]
        } else {
            0f
        }
        return Sample(vector = unitVec, pitchHz = medianPitch, activeFrames = activeIndices.size)
    }

    /** Verifies [pcm] against [profile]. */
    fun verify(
        pcm: ShortArray,
        profile: SpeakerProfile,
        forWake: Boolean,
        strict: Boolean = false,
        fromSample: Int = 0,
        toSample: Int = pcm.size,
    ): MatchResult {
        val sample = extract(pcm, fromSample, toSample)
            ?: return MatchResult(
                matched = !forWake,
                score = 0f,
                threshold = if (forWake) profile.wakeThreshold else profile.sessionThreshold,
                pitchOk = true,
                reason = "too_short",
            )
        return verifySample(sample, profile, forWake = forWake, strict = strict)
    }

    fun verifySample(
        sample: Sample,
        profile: SpeakerProfile,
        forWake: Boolean,
        strict: Boolean = false,
    ): MatchResult {
        val bestTemplate = profile.templates.maxOf { dot(it, sample.vector) }
        val centroidSim = dot(profile.centroid, sample.vector)
        val rawScore = 0.60f * bestTemplate + 0.40f * centroidSim

        var pitchOk = true
        var pitchPenalty = 0f
        if (profile.medianPitchHz > 0f && sample.pitchHz > 0f) {
            val ratio = maxOf(profile.medianPitchHz, sample.pitchHz) / minOf(profile.medianPitchHz, sample.pitchHz)
            val hardMaxRatio = if (strict) 1.38f else 1.52f
            if (ratio > hardMaxRatio) {
                pitchOk = false
                pitchPenalty = 0.25f
            } else if (ratio > 1.24f) {
                pitchPenalty = (ratio - 1.24f) * 0.35f
            }
        }

        val effectiveScore = rawScore - pitchPenalty
        val base = if (forWake) profile.wakeThreshold else profile.sessionThreshold
        val threshold = (base + if (strict) 0.04f else 0f).coerceAtMost(0.95f)
        val matched = pitchOk && effectiveScore >= threshold
        val reason = when {
            !pitchOk -> "pitch_mismatch"
            !matched -> "timbre_mismatch"
            else -> "owner"
        }
        return MatchResult(
            matched = matched,
            score = effectiveScore,
            threshold = threshold,
            pitchOk = pitchOk,
            reason = reason,
        )
    }

    fun unit(vec: FloatArray): FloatArray? {
        var sq = 0.0
        for (v in vec) sq += v * v
        val len = sqrt(sq).toFloat()
        if (len < 1e-6f) return null
        return FloatArray(vec.size) { vec[it] / len }
    }

    fun dot(a: FloatArray, b: FloatArray): Float {
        var sum = 0f
        val n = minOf(a.size, b.size)
        for (i in 0 until n) sum += a[i] * b[i]
        return sum
    }

    private fun computeFrameMfcc(
        pcm: ShortArray,
        offset: Int,
        real: FloatArray,
        imag: FloatArray,
        power: FloatArray,
        logMel: FloatArray,
    ): FloatArray? {
        var mean = 0.0
        for (i in 0 until FRAME_SAMPLES) mean += pcm[offset + i]
        mean /= FRAME_SAMPLES

        real.fill(0f)
        imag.fill(0f)
        var prev = (pcm[offset] - mean).toFloat()
        real[0] = prev * hannWindow[0]
        for (i in 1 until FRAME_SAMPLES) {
            val cur = (pcm[offset + i] - mean).toFloat()
            val emphasized = cur - PRE_EMPHASIS * prev
            real[i] = emphasized * hannWindow[i]
            prev = cur
        }

        fftInPlace(real, imag)

        for (b in 0 until SPECTRUM_BINS) {
            power[b] = (real[b] * real[b] + imag[b] * imag[b]) / FFT_SIZE
        }
        for (m in 0 until MEL_BANDS) {
            val weights = melFilters[m]
            var energy = 1e-6f
            for (b in 0 until SPECTRUM_BINS) {
                energy += power[b] * weights[b]
            }
            logMel[m] = ln(energy)
        }
        return FloatArray(MFCC_COUNT) { k ->
            val row = dctMatrix[k]
            var sum = 0f
            for (m in 0 until MEL_BANDS) sum += row[m] * logMel[m]
            sum
        }
    }

    private fun estimateFramePitch(pcm: ShortArray, offset: Int): Float? {
        var mean = 0.0
        for (i in 0 until FRAME_SAMPLES) mean += pcm[offset + i]
        mean /= FRAME_SAMPLES

        var bestLag = -1
        var bestCorr = 0f
        for (lag in MIN_PITCH_LAG..MAX_PITCH_LAG) {
            val len = FRAME_SAMPLES - lag
            var num = 0.0
            var e1 = 0.0
            var e2 = 0.0
            for (i in 0 until len) {
                val a = pcm[offset + i] - mean
                val b = pcm[offset + i + lag] - mean
                num += a * b
                e1 += a * a
                e2 += b * b
            }
            val denom = sqrt(e1 * e2)
            if (denom > 1.0) {
                val corr = (num / denom).toFloat()
                if (corr > bestCorr) {
                    bestCorr = corr
                    bestLag = lag
                }
            }
        }
        return if (bestLag > 0 && bestCorr >= MIN_VOICED_CORR) {
            SAMPLE_RATE.toFloat() / bestLag
        } else {
            null
        }
    }

    private fun rms(pcm: ShortArray, offset: Int, len: Int): Double {
        var mean = 0.0
        for (i in 0 until len) mean += pcm[offset + i]
        mean /= len
        var sum = 0.0
        for (i in 0 until len) {
            val d = pcm[offset + i] - mean
            sum += d * d
        }
        return sqrt(sum / len)
    }

    private fun buildMelFilterbank(): Array<FloatArray> {
        fun hzToMel(hz: Double) = 2595.0 * log10(1.0 + hz / 700.0)
        fun melToHz(mel: Double) = 700.0 * (10.0.pow(mel / 2595.0) - 1.0)

        val lowMel = hzToMel(80.0)
        val highMel = hzToMel(7600.0)
        val melPoints = DoubleArray(MEL_BANDS + 2) { i ->
            lowMel + (highMel - lowMel) * i / (MEL_BANDS + 1)
        }
        val bins = DoubleArray(MEL_BANDS + 2) { i ->
            (FFT_SIZE + 1) * melToHz(melPoints[i]) / SAMPLE_RATE
        }
        return Array(MEL_BANDS) { m ->
            val left = bins[m]
            val center = bins[m + 1]
            val right = bins[m + 2]
            FloatArray(SPECTRUM_BINS) { k ->
                val kf = k.toDouble()
                when {
                    kf > left && kf <= center && center > left -> ((kf - left) / (center - left)).toFloat()
                    kf > center && kf < right && right > center -> ((right - kf) / (right - center)).toFloat()
                    else -> 0f
                }
            }
        }
    }

    /** Iterative in-place radix-2 Cooley-Tukey FFT on power-of-two arrays. */
    private fun fftInPlace(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val half = len shr 1
            val angle = -2.0 * PI / len
            val wLenR = cos(angle).toFloat()
            val wLenI = sin(angle).toFloat()
            var start = 0
            while (start < n) {
                var wr = 1f
                var wi = 0f
                for (k in 0 until half) {
                    val u = start + k
                    val v = u + half
                    val tr = real[v] * wr - imag[v] * wi
                    val ti = real[v] * wi + imag[v] * wr
                    real[v] = real[u] - tr
                    imag[v] = imag[u] - ti
                    real[u] += tr
                    imag[u] += ti
                    val nextWr = wr * wLenR - wi * wLenI
                    wi = wr * wLenI + wi * wLenR
                    wr = nextWr
                }
                start += len
            }
            len = len shl 1
        }
    }
}

/** Enrolled owner voiceprint stored locally on the device (`owner_voice.bin`). */
class SpeakerProfile(
    val templates: List<FloatArray>,
    val centroid: FloatArray,
    val medianPitchHz: Float,
    val wakeThreshold: Float,
    val sessionThreshold: Float,
) {
    companion object {
        private const val FILE_NAME = "owner_voice.bin"
        private const val VERSION = 1

        fun create(samples: List<SpeakerBiometrics.Sample>): SpeakerProfile {
            val templates = samples.map { it.vector }
            val dim = templates.first().size
            val sum = FloatArray(dim)
            templates.forEach { t -> for (i in 0 until dim) sum[i] += t[i] }
            val centroid = SpeakerBiometrics.unit(sum) ?: templates.first()

            val pitches = samples.mapNotNull { it.pitchHz.takeIf { p -> p > 0f } }.sorted()
            val medianPitch = if (pitches.isNotEmpty()) pitches[pitches.size / 2] else 0f

            val intraMin = if (templates.size >= 2) {
                templates.indices.minOf { i ->
                    templates.filterIndexed { j, _ -> j != i }.maxOf { SpeakerBiometrics.dot(templates[i], it) }
                }
            } else {
                0.88f
            }
            val wakeThreshold = (intraMin - 0.06f).coerceIn(0.76f, 0.90f)
            val sessionThreshold = (wakeThreshold - 0.09f).coerceIn(0.68f, 0.82f)
            return SpeakerProfile(
                templates = templates,
                centroid = centroid,
                medianPitchHz = medianPitch,
                wakeThreshold = wakeThreshold,
                sessionThreshold = sessionThreshold,
            )
        }

        private fun file(context: Context) = File(context.filesDir, FILE_NAME)

        fun exists(context: Context): Boolean = file(context).exists()

        fun forget(context: Context) {
            file(context).delete()
        }

        fun save(context: Context, profile: SpeakerProfile) {
            DataOutputStream(file(context).outputStream().buffered()).use { out ->
                out.writeInt(VERSION)
                out.writeFloat(profile.medianPitchHz)
                out.writeFloat(profile.wakeThreshold)
                out.writeFloat(profile.sessionThreshold)
                out.writeInt(profile.templates.size)
                val dim = profile.centroid.size
                out.writeInt(dim)
                profile.centroid.forEach(out::writeFloat)
                profile.templates.forEach { t -> t.forEach(out::writeFloat) }
            }
        }

        fun load(context: Context): SpeakerProfile? = runCatching {
            DataInputStream(file(context).inputStream().buffered()).use { input ->
                if (input.readInt() != VERSION) return null
                val medianPitch = input.readFloat()
                val wakeThreshold = input.readFloat()
                val sessionThreshold = input.readFloat()
                val count = input.readInt()
                val dim = input.readInt()
                if (count <= 0 || dim <= 0 || dim > 256) return null
                val centroid = FloatArray(dim) { input.readFloat() }
                val templates = List(count) { FloatArray(dim) { input.readFloat() } }
                SpeakerProfile(templates, centroid, medianPitch, wakeThreshold, sessionThreshold)
            }
        }.getOrNull()
    }
}

/** Converts little-endian 16-bit PCM bytes (16 kHz mono) into a [ShortArray]. */
fun pcm16LeToShorts(bytes: ByteArray): ShortArray {
    val count = bytes.size / 2
    return ShortArray(count) { i ->
        val lo = bytes[i * 2].toInt() and 0xFF
        val hi = bytes[i * 2 + 1].toInt()
        ((hi shl 8) or lo).toShort()
    }
}

/**
 * Per-utterance speaker gate for [app.shilex.android.assistant.VoiceSession]:
 * buffers the first ~500 ms of speech onset to verify the owner's voiceprint without
 * cutting off the start of approved turns, and drops non-owner speech until silence returns.
 */
class SessionVoiceGate(
    private val enabled: () -> Boolean,
    private val profile: () -> SpeakerProfile?,
    private val strict: () -> Boolean,
    private val onDecision: ((SpeakerBiometrics.MatchResult) -> Unit)? = null,
) {
    private enum class State { Idle, Checking, Approved, Blocked }

    sealed interface Action {
        class Pass(val chunks: List<ByteArray>) : Action
        data object Hold : Action
        data object Drop : Action
    }

    private var state = State.Idle
    private val buffer = mutableListOf<ByteArray>()
    private var silenceChunks = 0

    @Synchronized
    fun reset() {
        state = State.Idle
        buffer.clear()
        silenceChunks = 0
    }

    @Synchronized
    fun onChunk(pcm: ByteArray, level: Int, speechThreshold: Int): Action {
        val spkProfile = if (enabled()) profile() else null
        if (spkProfile == null) {
            if (state != State.Idle) reset()
            return Action.Pass(listOf(pcm))
        }

        val speaking = level >= speechThreshold
        return when (state) {
            State.Idle -> {
                if (!speaking) {
                    Action.Pass(listOf(pcm))
                } else {
                    state = State.Checking
                    buffer.clear()
                    buffer += pcm.copyOf()
                    silenceChunks = 0
                    Action.Hold
                }
            }
            State.Checking -> {
                buffer += pcm.copyOf()
                silenceChunks = if (speaking) 0 else silenceChunks + 1
                if (buffer.size >= ONSET_CHUNKS || silenceChunks >= SHORT_SILENCE_CHUNKS) {
                    val combinedBytes = ByteArray(buffer.sumOf { it.size })
                    var offset = 0
                    buffer.forEach { chunk ->
                        chunk.copyInto(combinedBytes, offset)
                        offset += chunk.size
                    }
                    val shorts = pcm16LeToShorts(combinedBytes)
                    val result = SpeakerBiometrics.verify(shorts, spkProfile, forWake = false, strict = strict())
                    onDecision?.invoke(result)
                    val pass = result.matched || result.reason == "too_short"
                    if (pass) {
                        val out = buffer.toList()
                        buffer.clear()
                        state = if (silenceChunks >= SILENCE_RESET_CHUNKS) State.Idle else State.Approved
                        Action.Pass(out)
                    } else {
                        buffer.clear()
                        state = State.Blocked
                        silenceChunks = 0
                        Action.Drop
                    }
                } else {
                    Action.Hold
                }
            }
            State.Approved -> {
                silenceChunks = if (speaking) 0 else silenceChunks + 1
                if (silenceChunks >= SILENCE_RESET_CHUNKS) {
                    state = State.Idle
                    silenceChunks = 0
                }
                Action.Pass(listOf(pcm))
            }
            State.Blocked -> {
                silenceChunks = if (speaking) 0 else silenceChunks + 1
                if (silenceChunks >= SILENCE_RESET_CHUNKS) {
                    state = State.Idle
                    silenceChunks = 0
                }
                Action.Drop
            }
        }
    }

    companion object {
        private const val ONSET_CHUNKS = 5 // 500 ms at 100 ms/chunk
        private const val SHORT_SILENCE_CHUNKS = 3 // 300 ms
        private const val SILENCE_RESET_CHUNKS = 7 // 700 ms (matches Gemini silenceDurationMs)
    }
}

