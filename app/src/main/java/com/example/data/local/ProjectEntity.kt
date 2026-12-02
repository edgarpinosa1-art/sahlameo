package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val thumbnailPath: String?,
    val aspectRatioName: String,
    val clipsJson: String,
    val overlaysJson: String,
    val enhanceJson: String,
    val totalDurationMs: Long,
    val bgmUriString: String? = null,
    val bgmTitle: String? = null,
    val bgmVolume: Float = 0.65f,
    val bgmLoop: Boolean = true,
    val bgmFadeInMs: Long = 500L,
    val bgmFadeOutMs: Long = 800L,
    val bgmAutoDuck: Boolean = false,
    val visualFxName: String = "NONE",
    val canvasBackgroundName: String = "BLURRED_VIDEO",
    val stickersJson: String = "[]",
    val voiceoverUriString: String? = null,
    val voiceoverTitle: String? = null,
    val voiceoverVolume: Float = 1.0f,
    val beatMarkersJson: String = "[]",
)
