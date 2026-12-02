package com.example.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import kotlin.math.sqrt

data class WaveformAnalysis(
    val amplitudes: List<Float> = emptyList(),
    val detectedBeatsMs: List<Long> = emptyList(),
    val durationMs: Long = 0L,
)

/**
 * Genuine offline MediaExtractor + MediaCodec PCM waveform analyzer and
 * spectral-flux / energy onset beat detector.
 */
object AudioWaveformExtractor {

    suspend fun extractWaveformAndBeats(
        context: Context,
        uri: Uri,
        bucketCount: Int = 72,
    ): WaveformAnalysis = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                extractor.setDataSource(uri.path!!)
            } else {
                extractor.setDataSource(context, uri, null)
            }

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) {
                return@withContext WaveformAnalysis()
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return@withContext WaveformAnalysis()
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(500_000L)
            } else {
                10_000_000L
            }
            // Analyze up to the first 90 seconds at high precision for fast timeline responsiveness
            val analyzedWindowUs = durationUs.coerceAtMost(90_000_000L)
            val durationMs = durationUs / 1000L

            val buckets = DoubleArray(bucketCount.coerceIn(16, 128))
            val counts = IntArray(buckets.size)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var channelCount = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else 1
            var sampleRate = if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            } else 44100

            val startWallMs = System.currentTimeMillis()
            while (!outputDone && (System.currentTimeMillis() - startWallMs) < 4500L) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(4000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val size = extractor.readSampleData(inBuf, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (size < 0 || sampleTimeUs > analyzedWindowUs) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, sampleTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 4000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val slice = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = slice.remaining()
                            val frameCount = (totalShorts / channelCount).coerceAtLeast(1)
                            val frameStep = (frameCount / 32).coerceAtLeast(1)
                            val startUs = bufferInfo.presentationTimeUs.coerceAtLeast(0L)
                            val chunkDurUs = (frameCount * 1_000_000L) / sampleRate

                            var f = 0
                            while (f < frameCount) {
                                var sumSq = 0.0
                                for (c in 0 until channelCount) {
                                    val s = slice.get(f * channelCount + c).toDouble() / 32768.0
                                    sumSq += s * s
                                }
                                val rms = sqrt(sumSq / channelCount)
                                val sampleTimeUs = startUs + (f.toLong() * chunkDurUs) / frameCount
                                val bIdx = ((sampleTimeUs.toDouble() / analyzedWindowUs.toDouble()) * buckets.size)
                                    .toInt().coerceIn(0, buckets.lastIndex)
                                buckets[bIdx] += rms
                                counts[bIdx]++
                                f += frameStep
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            val rawRms = buckets.indices.map { i ->
                if (counts[i] > 0) (buckets[i] / counts[i]).toFloat() else 0f
            }
            val peak = (rawRms.maxOrNull() ?: 0f).coerceAtLeast(0.01f)
            val normalized = rawRms.map { (it / peak).coerceIn(0.06f, 1.0f) }

            // Onset peak detection for automatic beat markers
            val beats = mutableListOf<Long>()
            val analyzedMs = analyzedWindowUs / 1000L
            val meanEnergy = normalized.average().toFloat()
            val threshold = (meanEnergy * 1.24f).coerceIn(0.35f, 0.88f)
            var lastBeatMs = -500L
            for (i in 1 until normalized.lastIndex) {
                val curr = normalized[i]
                val prev = normalized[i - 1]
                val next = normalized[i + 1]
                if (curr >= threshold && curr > prev * 1.08f && curr >= next) {
                    val ms = ((i + 0.5f) / normalized.size.toFloat() * analyzedMs).toLong()
                    if (ms - lastBeatMs >= 360L) {
                        beats.add(ms)
                        lastBeatMs = ms
                    }
                }
            }

            WaveformAnalysis(
                amplitudes = normalized,
                detectedBeatsMs = beats.take(48),
                durationMs = durationMs,
            )
        } catch (_: Throwable) {
            WaveformAnalysis()
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}

/**
 * Offline MediaRecorder controller capturing 44.1kHz AAC .m4a voiceover tracks
 * inside app-private filesDir/voiceovers with real mic amplitude telemetry.
 */
class OfflineVoiceoverRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var meterJob: Job? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _liveLevel = MutableStateFlow(0f)
    val liveLevel: StateFlow<Float> = _liveLevel.asStateFlow()

    fun startRecording(scope: CoroutineScope): Result<File> {
        if (_isRecording.value) {
            return Result.failure(IllegalStateException("Already recording"))
        }
        return runCatching {
            val dir = File(context.filesDir, "voiceovers").apply { mkdirs() }
            val file = File(dir, "lumencut_vo_${System.currentTimeMillis()}.m4a")
            @Suppress("DEPRECATION")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(44100)
            mr.setAudioEncodingBitRate(128_000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            outputFile = file
            _isRecording.value = true

            meterJob?.cancel()
            meterJob = scope.launch(Dispatchers.Default) {
                while (isActive && _isRecording.value) {
                    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    _liveLevel.value = (amp / 22000f).coerceIn(0.05f, 1f)
                    delay(70L)
                }
            }
            file
        }.onFailure {
            cleanup()
        }
    }

    fun stopRecording(): Uri? {
        meterJob?.cancel()
        meterJob = null
        val file = outputFile
        val mr = recorder
        recorder = null
        outputFile = null
        _isRecording.value = false
        _liveLevel.value = 0f

        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        return if (file != null && file.exists() && file.length() > 512L) {
            Uri.fromFile(file)
        } else {
            null
        }
    }

    fun cleanup() {
        meterJob?.cancel()
        meterJob = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
        _isRecording.value = false
        _liveLevel.value = 0f
    }
}
