package com.example.data.local

import com.example.data.model.AspectRatioMode
import com.example.data.model.CanvasBackgroundMode
import com.example.data.model.EditorProject
import com.example.data.model.EnhanceSettings
import com.example.data.model.ExportRecord
import com.example.data.model.StickerOverlayItem
import com.example.data.model.TextOverlayItem
import com.example.data.model.VideoClipItem
import com.example.data.model.VisualFxPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ProjectRepository(private val dao: ProjectDao) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val projects: Flow<List<EditorProject>> = dao.observeAllProjects().map { list ->
        list.map { it.toDomain() }
    }

    val exports: Flow<List<ExportRecord>> = dao.observeAllExports().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun getProject(id: String): EditorProject? {
        return dao.getProjectById(id)?.toDomain()
    }

    suspend fun saveProject(project: EditorProject) {
        dao.upsertProject(project.toEntity())
    }

    suspend fun deleteProject(id: String) {
        dao.deleteProjectById(id)
    }

    suspend fun saveExportRecord(record: ExportRecord) {
        dao.insertExport(record.toEntity())
    }

    suspend fun deleteExportRecord(id: String) {
        dao.deleteExportById(id)
    }

    private fun ProjectEntity.toDomain(): EditorProject {
        val clips = runCatching { json.decodeFromString<List<VideoClipItem>>(clipsJson) }
            .getOrDefault(emptyList())
        val overlays = runCatching { json.decodeFromString<List<TextOverlayItem>>(overlaysJson) }
            .getOrDefault(emptyList())
        val enhance = runCatching { json.decodeFromString<EnhanceSettings>(enhanceJson) }
            .getOrDefault(EnhanceSettings())
        val ratio = AspectRatioMode.entries.find { it.name == aspectRatioName }
            ?: AspectRatioMode.ORIGINAL
        val visualFx = VisualFxPreset.entries.find { it.name == visualFxName }
            ?: VisualFxPreset.NONE
        val canvasBg = CanvasBackgroundMode.entries.find { it.name == canvasBackgroundName }
            ?: CanvasBackgroundMode.BLURRED_VIDEO
        val stickers = runCatching { json.decodeFromString<List<StickerOverlayItem>>(stickersJson) }
            .getOrDefault(emptyList())
        val beatMarkers = runCatching { json.decodeFromString<List<Long>>(beatMarkersJson) }
            .getOrDefault(emptyList())

        return EditorProject(
            id = id,
            title = title,
            createdAtMs = createdAtMs,
            updatedAtMs = updatedAtMs,
            thumbnailPath = thumbnailPath,
            aspectRatio = ratio,
            clips = clips,
            overlays = overlays,
            enhance = enhance,
            bgmUriString = bgmUriString,
            bgmTitle = bgmTitle,
            bgmVolume = bgmVolume,
            bgmLoop = bgmLoop,
            bgmFadeInMs = bgmFadeInMs,
            bgmFadeOutMs = bgmFadeOutMs,
            bgmAutoDuck = bgmAutoDuck,
            visualFx = visualFx,
            canvasBackground = canvasBg,
            stickers = stickers,
            voiceoverUriString = voiceoverUriString,
            voiceoverTitle = voiceoverTitle,
            voiceoverVolume = voiceoverVolume,
            beatMarkersMs = beatMarkers,
        )
    }

    private fun EditorProject.toEntity(): ProjectEntity {
        return ProjectEntity(
            id = id,
            title = title,
            createdAtMs = createdAtMs,
            updatedAtMs = System.currentTimeMillis(),
            thumbnailPath = thumbnailPath,
            aspectRatioName = aspectRatio.name,
            clipsJson = json.encodeToString(clips),
            overlaysJson = json.encodeToString(overlays),
            enhanceJson = json.encodeToString(enhance),
            totalDurationMs = totalDurationMs,
            bgmUriString = bgmUriString,
            bgmTitle = bgmTitle,
            bgmVolume = bgmVolume,
            bgmLoop = bgmLoop,
            bgmFadeInMs = bgmFadeInMs,
            bgmFadeOutMs = bgmFadeOutMs,
            bgmAutoDuck = bgmAutoDuck,
            visualFxName = visualFx.name,
            canvasBackgroundName = canvasBackground.name,
            stickersJson = json.encodeToString(stickers),
            voiceoverUriString = voiceoverUriString,
            voiceoverTitle = voiceoverTitle,
            voiceoverVolume = voiceoverVolume,
            beatMarkersJson = json.encodeToString(beatMarkersMs),
        )
    }

    private fun ExportHistoryEntity.toDomain(): ExportRecord {
        return ExportRecord(
            id = id,
            projectTitle = projectTitle,
            outputUriString = outputUriString,
            filePath = filePath,
            resolutionLabel = resolutionLabel,
            fps = fps,
            fileSizeBytes = fileSizeBytes,
            durationMs = durationMs,
            upscaleTag = upscaleTag,
            createdAtMs = createdAtMs,
        )
    }

    private fun ExportRecord.toEntity(): ExportHistoryEntity {
        return ExportHistoryEntity(
            id = id,
            projectTitle = projectTitle,
            outputUriString = outputUriString,
            filePath = filePath,
            resolutionLabel = resolutionLabel,
            fps = fps,
            fileSizeBytes = fileSizeBytes,
            durationMs = durationMs,
            upscaleTag = upscaleTag,
            createdAtMs = createdAtMs,
        )
    }
}
