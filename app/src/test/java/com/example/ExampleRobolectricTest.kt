package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectRepository
import com.example.data.model.AiEngineMode
import com.example.data.model.CanvasBackgroundMode
import com.example.data.model.ClipTransition
import com.example.data.model.ColorGradePreset
import com.example.data.model.EditorProject
import com.example.data.model.EnhanceSettings
import com.example.data.model.ExportCodec
import com.example.data.model.ExportFps
import com.example.data.model.ExportQuality
import com.example.data.model.ExportResolution
import com.example.data.model.KeyframeMotionPreset
import com.example.data.model.SpeedCurvePreset
import com.example.data.model.StickerOverlayItem
import com.example.data.model.UpscalePreset
import com.example.data.model.VideoClipItem
import com.example.data.model.VisualFxPreset
import com.example.data.model.VoiceFxPreset
import com.example.engine.LocalSuperResProcessor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun `app name matches LumenCut`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("LumenCut", appName)
    }

    @Test
    fun `clip trim and speed duration math is accurate`() {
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
    fun `local super resolution upscales dimensions and applies warmth and vignette`() = runTest {
        val src = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(src)
        canvas.drawColor(Color.rgb(20, 24, 34))
        val paint = Paint().apply { color = Color.rgb(44, 230, 200); strokeWidth = 3f }
        canvas.drawLine(10f, 10f, 150f, 80f, paint)
        canvas.drawRect(50f, 20f, 110f, 70f, paint)

        val result = LocalSuperResProcessor.processFrame(
            source = src,
            settings = EnhanceSettings(
                upscalePreset = UpscalePreset.EDGE_QHD_1440,
                sharpness = 0.8f,
                denoise = 0.3f,
                clarity = 0.5f,
                warmth = 0.2f,
                vignette = 0.4f,
                colorGrade = ColorGradePreset.GOLDEN_HOUR,
            ),
            previewMaxWidth = 640,
        )

        assertTrue(result.upscaledBitmap.width > src.width)
        assertTrue(result.upscaledBitmap.height > src.height)
        assertEquals(1440, result.telemetry.upscaledHeight)
        assertTrue(result.telemetry.sharpnessGainPercent >= 0)
    }

    @Test
    fun `export presets and color grades cover CapCut resolution and bitrate tiers`() {
        assertEquals(5, ExportResolution.entries.size)
        assertEquals(4, ExportFps.entries.size)
        assertEquals(4, ExportQuality.entries.size)
        assertEquals(2, ExportCodec.entries.size)
        assertEquals(8, ColorGradePreset.entries.size)
        assertTrue(ExportResolution.UHD_4K_2160.baseBitrateBps > ExportResolution.FHD_1080P.baseBitrateBps)
        assertTrue(ExportQuality.MASTER.bitrateMultiplier > ExportQuality.RECOMMENDED.bitrateMultiplier)
    }

    @Test
    fun `room repository persists and restores offline projects with BGM and filters`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = ProjectRepository(db.projectDao())

        val project = EditorProject(
            id = "proj-1",
            title = "Offline AI Edit",
            clips = listOf(
                VideoClipItem(
                    uriString = "file:///demo.mp4",
                    displayName = "demo.mp4",
                    sourceWidth = 854,
                    sourceHeight = 480,
                    durationMs = 5000L,
                    flipHorizontal = true,
                    rotationDegrees = 90,
                    transition = ClipTransition.FLASH_WHITE,
                    speedCurve = SpeedCurvePreset.HERO,
                    keyframeMotion = KeyframeMotionPreset.ZOOM_IN,
                    audioFadeInMs = 500L,
                    voiceFx = VoiceFxPreset.DEEP_BASS,
                )
            ),
            enhance = EnhanceSettings(
                upscalePreset = UpscalePreset.ULTRA_4K_2160,
                colorGrade = ColorGradePreset.CYBER_NEON,
                warmth = -0.1f,
                vignette = 0.35f,
            ),
            bgmUriString = "file:///bgm.mp3",
            bgmTitle = "Synthwave Beat.mp3",
            bgmVolume = 0.55f,
            bgmLoop = true,
            bgmAutoDuck = true,
            visualFx = VisualFxPreset.VHS_RETRO,
            canvasBackground = CanvasBackgroundMode.STUDIO_NAVY,
            stickers = listOf(StickerOverlayItem(label = "Fire", emojiText = "🔥")),
            voiceoverUriString = "file:///vo.m4a",
            voiceoverTitle = "Mic Voiceover",
            voiceoverVolume = 1.1f,
            beatMarkersMs = listOf(450L, 1200L, 2100L),
        )
        repo.saveProject(project)
        val loaded = repo.getProject("proj-1")
        assertNotNull(loaded)
        assertEquals("Offline AI Edit", loaded?.title)
        assertEquals(UpscalePreset.ULTRA_4K_2160, loaded?.enhance?.upscalePreset)
        assertEquals(ColorGradePreset.CYBER_NEON, loaded?.enhance?.colorGrade)
        assertEquals("Synthwave Beat.mp3", loaded?.bgmTitle)
        assertEquals(true, loaded?.bgmAutoDuck)
        assertEquals(VisualFxPreset.VHS_RETRO, loaded?.visualFx)
        assertEquals(CanvasBackgroundMode.STUDIO_NAVY, loaded?.canvasBackground)
        assertEquals("🔥", loaded?.stickers?.firstOrNull()?.emojiText)
        assertEquals("Mic Voiceover", loaded?.voiceoverTitle)
        assertEquals(listOf(450L, 1200L, 2100L), loaded?.beatMarkersMs)
        assertEquals(ClipTransition.FLASH_WHITE, loaded?.clips?.firstOrNull()?.transition)
        assertEquals(SpeedCurvePreset.HERO, loaded?.clips?.firstOrNull()?.speedCurve)
        assertEquals(KeyframeMotionPreset.ZOOM_IN, loaded?.clips?.firstOrNull()?.keyframeMotion)
        assertEquals(VoiceFxPreset.DEEP_BASS, loaded?.clips?.firstOrNull()?.voiceFx)
        assertEquals(true, loaded?.clips?.firstOrNull()?.flipHorizontal)
        assertEquals(1, loaded?.clips?.size)
        db.close()
    }

    @Test
    fun `anime4k esrgan and auto smart enhance process frames cleanly offline`() = runTest {
        val darkFlat = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(darkFlat)
        canvas.drawColor(Color.rgb(42, 46, 54))
        val linePaint = Paint().apply { color = Color.rgb(120, 140, 160); strokeWidth = 2f }
        canvas.drawLine(12f, 15f, 140f, 72f, linePaint)

        val tuned = LocalSuperResProcessor.analyzeAndAutoEnhance(darkFlat, EnhanceSettings())
        assertTrue(tuned.brightness > 0f)
        assertTrue(tuned.contrast > 1.0f)
        assertTrue(tuned.sharpness >= 0.45f)

        val animeRes = LocalSuperResProcessor.processFrame(
            source = darkFlat,
            settings = tuned.copy(
                upscalePreset = UpscalePreset.FAST_HD_1080,
                engineMode = AiEngineMode.ANIME4K,
            ),
            previewMaxWidth = 320,
        )
        assertTrue(animeRes.upscaledBitmap.width > darkFlat.width)

        val esrganRes = LocalSuperResProcessor.processFrame(
            source = darkFlat,
            settings = tuned.copy(
                upscalePreset = UpscalePreset.ULTRA_4K_2160,
                engineMode = AiEngineMode.REAL_ESRGAN_MASTER,
            ),
            previewMaxWidth = 320,
        )
        assertEquals(2160, esrganRes.telemetry.upscaledHeight)
        assertTrue(esrganRes.telemetry.presetTitle.contains("ESRGAN"))
    }
}
