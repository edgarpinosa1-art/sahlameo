package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exports")
data class ExportHistoryEntity(
    @PrimaryKey val id: String,
    val projectTitle: String,
    val outputUriString: String,
    val filePath: String,
    val resolutionLabel: String,
    val fps: Int,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val upscaleTag: String,
    val createdAtMs: Long,
)
