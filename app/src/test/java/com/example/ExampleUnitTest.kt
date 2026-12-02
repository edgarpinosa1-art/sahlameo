package com.example

import com.example.data.model.AiEngineMode
import com.example.data.model.CanvasBackgroundMode
import com.example.data.model.ClipTransition
import com.example.data.model.ColorGradePreset
import com.example.data.model.CutoutMode
import com.example.data.model.ExportCodec
import com.example.data.model.ExportFps
import com.example.data.model.ExportQuality
import com.example.data.model.ExportResolution
import com.example.data.model.KeyframeMotionPreset
import com.example.data.model.SpeedCurvePreset
import com.example.data.model.StickerOverlayItem
import com.example.data.model.TextAnimationStyle
import com.example.data.model.VideoClipItem
import com.example.data.model.VisualFxPreset
import com.example.data.model.VoiceFxPreset
import com.example.engine.StudioEnvelopeAudioProcessor
import com.example.engine.VelocityCurveSpeedProvider
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun clip_trim_and_speed_math_is_accurate() {
        val clip = VideoClipItem(
            uriString = "file:///sample.mp4",
            displayName = "sample.mp4",
            sourceWidth = 854,
            sourceHeight = 480,
            durationMs = 10_000L,
            trimStartMs = 2_000L,
            trimEndMs = 8_000L,
            speed = 2.0f,
            flipHorizontal = true,
            zoomScale = 1.35f,
        )
        assertEquals(6_000L, clip.trimmedSourceDurationMs)
        assertEquals(3_000L, clip.effectiveTimelineDurationMs)
        assertTrue(clip.flipHorizontal)
        assertEquals(1.35f, clip.zoomScale, 0.001f)
    }

    @Test
    fun export_presets_and_color_grades_are_valid() {
        assertEquals(5, ExportResolution.entries.size)
        assertEquals(4, ExportFps.entries.size)
        assertEquals(4, ExportQuality.entries.size)
        assertEquals(2, ExportCodec.entries.size)
        assertEquals(8, ColorGradePreset.entries.size)
        assertTrue(ExportResolution.UHD_4K_2160.baseBitrateBps > ExportResolution.FHD_1080P.baseBitrateBps)
        assertTrue(ExportQuality.MASTER.bitrateMultiplier > ExportQuality.RECOMMENDED.bitrateMultiplier)
    }

    @Test
    fun ai_engine_modes_and_cutout_modes_are_configured() {
        assertEquals(4, AiEngineMode.entries.size)
        assertEquals(listOf(0, 1, 2, 3), AiEngineMode.entries.map { it.shaderIndex })
        assertEquals(4, CutoutMode.entries.size)
        assertTrue(AiEngineMode.ANIME4K.licenseTag.contains("MIT"))
        assertTrue(AiEngineMode.SPAN_TENSOR.licenseTag.contains("Apache"))
    }

    @Test
    fun transitions_keyframes_velocity_curves_and_audio_envelope_work() {
        assertEquals(5, ClipTransition.entries.size)
        assertEquals(5, KeyframeMotionPreset.entries.size)
        assertEquals(5, SpeedCurvePreset.entries.size)
        assertEquals(4, TextAnimationStyle.entries.size)

        val heroMid = SpeedCurvePreset.HERO.speedAtProgress(0.5f)
        val heroStart = SpeedCurvePreset.HERO.speedAtProgress(0.0f)
        assertTrue(heroStart > 1.5f)
        assertTrue(heroMid < 0.6f)

        val provider = VelocityCurveSpeedProvider(SpeedCurvePreset.BULLET, 4_000L)
        assertTrue(provider.getSpeed(0L) > 2.0f)
        assertTrue(provider.getNextSpeedChangeTimeUs(0L) > 0L)

        val processor = StudioEnvelopeAudioProcessor(
            baseGain = 1.0f,
            totalDurationMs = 2_000L,
            fadeInMs = 1_000L,
            fadeOutMs = 0L,
            duckIntervalsMs = listOf(1_000L to 2_000L),
            duckFactor = 0.4f,
        )
        processor.configure(AudioProcessor.AudioFormat(44100, 1, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        assertTrue(processor.isActive)

        val pcm = ByteBuffer.allocateDirect(200).order(ByteOrder.LITTLE_ENDIAN)
        repeat(100) { pcm.putShort(10_000) }
        pcm.flip()
        processor.queueInput(pcm)
        val out = processor.output
        assertEquals(200, out.remaining())
        // First sample at t=0ms should be faded down to 0 during 1000ms fade-in
        val firstSample = out.order(ByteOrder.LITTLE_ENDIAN).short.toInt()
        assertEquals(0, firstSample)
    }

    @Test
    fun visual_fx_canvas_stickers_and_voice_fx_dsp_work() {
        assertEquals(5, VisualFxPreset.entries.size)
        assertEquals(4, CanvasBackgroundMode.entries.size)
        assertEquals(5, VoiceFxPreset.entries.size)
        assertTrue(VoiceFxPreset.DEEP_BASS.pitchMultiplier < 0.9f)
        assertTrue(VoiceFxPreset.CHIPMUNK.pitchMultiplier > 1.2f)

        val sticker = StickerOverlayItem(
            label = "Fire",
            emojiText = "🔥",
            startMs = 500L,
            endMs = 3500L,
        )
        assertEquals("🔥", sticker.emojiText)

        for (fx in listOf(VoiceFxPreset.ECHO_REVERB, VoiceFxPreset.RADIO_LOFI, VoiceFxPreset.DEEP_BASS)) {
            val voiceProc = StudioEnvelopeAudioProcessor(
                baseGain = 1.0f,
                totalDurationMs = 1000L,
                fadeInMs = 0L,
                fadeOutMs = 0L,
                voiceFx = fx,
            )
            voiceProc.configure(AudioProcessor.AudioFormat(44100, 1, C.ENCODING_PCM_16BIT))
            voiceProc.flush(AudioProcessor.StreamMetadata.DEFAULT)
            assertTrue(voiceProc.isActive)

            val pcm = ByteBuffer.allocateDirect(128).order(ByteOrder.LITTLE_ENDIAN)
            repeat(64) { pcm.putShort(8000) }
            pcm.flip()
            voiceProc.queueInput(pcm)
            assertEquals(128, voiceProc.output.remaining())
        }
    }
}
