package com.example.engine

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import com.example.data.model.SpeedCurvePreset
import com.example.data.model.VoiceFxPreset
import java.nio.ByteBuffer
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * Piecewise smooth SpeedProvider for Media3 Transformer's synchronized
 * audio+video speed ramp pipeline.
 */
@OptIn(UnstableApi::class)
class VelocityCurveSpeedProvider(
    private val curve: SpeedCurvePreset,
    trimmedSourceDurationMs: Long,
) : SpeedProvider {

    private val durationUs = (trimmedSourceDurationMs * 1000L).coerceAtLeast(250_000L)
    private val stepUs = 120_000L

    override fun getSpeed(timeUs: Long): Float {
        val frac = (timeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
        return curve.speedAtProgress(frac).coerceIn(0.25f, 4.0f)
    }

    override fun getNextSpeedChangeTimeUs(timeUs: Long): Long {
        if (curve == SpeedCurvePreset.CUSTOM) return C.TIME_UNSET
        val next = ((timeUs / stepUs) + 1L) * stepUs
        return if (next >= durationUs) C.TIME_UNSET else next
    }
}

/**
 * Sample-accurate 16-bit PCM AudioProcessor implementing smooth clip/BGM volume,
 * fade-in, fade-out, automatic music ducking, and offline Voice FX DSP
 * (Hall Echo Reverb, Vintage Radio bandpass, Deep Bass warm shelf).
 */
@OptIn(UnstableApi::class)
class StudioEnvelopeAudioProcessor(
    private val baseGain: Float,
    private val totalDurationMs: Long,
    private val fadeInMs: Long,
    private val fadeOutMs: Long,
    private val duckIntervalsMs: List<Pair<Long, Long>> = emptyList(),
    private val duckFactor: Float = 0.35f,
    private val voiceFx: VoiceFxPreset = VoiceFxPreset.NORMAL,
) : BaseAudioProcessor() {

    private var framesProcessed: Long = 0L
    private var echoBuffer = FloatArray(0)
    private var echoCursor = 0
    private var echoDelayFrames = 7056
    private var lpPrev = FloatArray(8)
    private var hpPrevIn = FloatArray(8)
    private var hpPrevOut = FloatArray(8)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        val ch = inputAudioFormat.channelCount.coerceIn(1, 8)
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        echoDelayFrames = ((sr * 165L) / 1000L).toInt().coerceAtLeast(512)
        echoBuffer = FloatArray(echoDelayFrames * ch)
        echoCursor = 0
        lpPrev = FloatArray(ch)
        hpPrevIn = FloatArray(ch)
        hpPrevOut = FloatArray(ch)
        return inputAudioFormat
    }

    override fun isActive(): Boolean {
        return inputAudioFormat != AudioProcessor.AudioFormat.NOT_SET &&
            (baseGain < 0.99f || fadeInMs > 0L || fadeOutMs > 0L || duckIntervalsMs.isNotEmpty() || voiceFx != VoiceFxPreset.NORMAL)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val bytesPerFrame = channels * 2
        val frameCount = remaining / bytesPerFrame

        val outBuffer = replaceOutputBuffer(remaining)
        for (f in 0 until frameCount) {
            val timeMs = (framesProcessed * 1000L) / sampleRate
            val gain = computeGainAtMs(timeMs)
            for (ch in 0 until channels) {
                val raw = inputBuffer.short.toFloat() / 32768f
                val fxSample = applyVoiceFxDsp(raw * gain, ch.coerceAtMost(7))
                val clamped = (fxSample * 32767f).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outBuffer.putShort(clamped.toShort())
            }
            if (voiceFx == VoiceFxPreset.ECHO_REVERB) {
                echoCursor = (echoCursor + 1) % echoDelayFrames
            }
            framesProcessed++
        }
        if (inputBuffer.hasRemaining()) {
            outBuffer.put(inputBuffer)
        }
        outBuffer.flip()
    }

    private fun applyVoiceFxDsp(x: Float, ch: Int): Float {
        return when (voiceFx) {
            VoiceFxPreset.NORMAL, VoiceFxPreset.CHIPMUNK -> x
            VoiceFxPreset.DEEP_BASS -> {
                // Warm low-shelf boost via 1-pole low-pass mix
                val lp = lpPrev[ch] + 0.14f * (x - lpPrev[ch])
                lpPrev[ch] = lp
                (x * 0.78f + lp * 0.55f).coerceIn(-0.98f, 0.98f)
            }
            VoiceFxPreset.ECHO_REVERB -> {
                if (echoBuffer.isEmpty()) return x
                val chCount = inputAudioFormat.channelCount.coerceAtLeast(1)
                val idx = echoCursor * chCount + (ch % chCount)
                val delayed = echoBuffer[idx]
                val wet = (x + delayed * 0.45f).coerceIn(-0.98f, 0.98f)
                echoBuffer[idx] = (x * 0.55f + delayed * 0.36f).coerceIn(-0.98f, 0.98f)
                wet
            }
            VoiceFxPreset.RADIO_LOFI -> {
                // Bandpass 350Hz..3.2kHz + vintage soft saturation
                val hp = 0.92f * (hpPrevOut[ch] + x - hpPrevIn[ch])
                hpPrevIn[ch] = x
                hpPrevOut[ch] = hp
                val lp = lpPrev[ch] + 0.28f * (hp - lpPrev[ch])
                lpPrev[ch] = lp
                tanh((lp * 1.45f).toDouble()).toFloat().coerceIn(-0.95f, 0.95f)
            }
        }
    }

    private fun computeGainAtMs(timeMs: Long): Float {
        var g = baseGain.coerceIn(0f, 1.5f)
        if (fadeInMs > 0L && timeMs < fadeInMs) {
            g *= (timeMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
        }
        if (fadeOutMs > 0L && totalDurationMs > fadeOutMs) {
            val fadeStart = totalDurationMs - fadeOutMs
            if (timeMs > fadeStart) {
                val rem = (totalDurationMs - timeMs).coerceAtLeast(0L)
                g *= (rem.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f)
            }
        }
        if (duckIntervalsMs.isNotEmpty()) {
            val rampMs = 240f
            var duckBlend = 0f
            for ((start, end) in duckIntervalsMs) {
                if (timeMs in start..end) {
                    val inFade = ((timeMs - start) / rampMs).coerceIn(0f, 1f)
                    val outFade = ((end - timeMs) / rampMs).coerceIn(0f, 1f)
                    val local = minOf(inFade, outFade)
                    if (local > duckBlend) duckBlend = local
                }
            }
            g *= (1f - duckBlend * (1f - duckFactor))
        }
        return g
    }

    override fun onFlush() {
        framesProcessed = 0L
        echoBuffer.fill(0f)
        echoCursor = 0
        lpPrev.fill(0f)
        hpPrevIn.fill(0f)
        hpPrevOut.fill(0f)
    }

    override fun onReset() {
        onFlush()
    }
}
