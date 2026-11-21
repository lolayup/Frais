package com.khaled.frais.island.service

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import androidx.core.content.getSystemService

data class DownloadStatus(
    val hasActiveDownloads: Boolean,
    val progress: Float? // null = no download, -1f = indeterminate, 0f..1f = progress
)

object DownloadDetector {
    fun getActiveDownloadStatus(context: Context): DownloadStatus {
        return runCatching {
            val dm = context.getSystemService<DownloadManager>() ?: return DownloadStatus(false, null)
            val query = DownloadManager.Query().setFilterByStatus(
                DownloadManager.STATUS_RUNNING or DownloadManager.STATUS_PENDING or DownloadManager.STATUS_PAUSED
            )
            val cursor: Cursor = dm.query(query) ?: return DownloadStatus(false, null)

            var totalBytesDownloaded = 0L
            var totalBytesExpected = 0L
            var activeCount = 0
            var hasUnknownSize = false

            cursor.use {
                val downloadedColumn = it.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalColumn = it.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)

                while (it.moveToNext()) {
                    activeCount++
                    val downloaded = if (downloadedColumn >= 0) it.getLong(downloadedColumn) else 0L
                    val total = if (totalColumn >= 0) it.getLong(totalColumn) else -1L

                    totalBytesDownloaded += downloaded
                    if (total > 0) {
                        totalBytesExpected += total
                    } else {
                        hasUnknownSize = true
                    }
                }
            }

            if (activeCount == 0) {
                return DownloadStatus(false, null)
            }

            if (hasUnknownSize || totalBytesExpected <= 0) {
                return DownloadStatus(true, -1f) // Indeterminate
            }

            val progress = (totalBytesDownloaded.toFloat() / totalBytesExpected.toFloat()).coerceIn(0f, 1f)
            DownloadStatus(true, progress)
        }.getOrDefault(DownloadStatus(false, null))
    }
}
