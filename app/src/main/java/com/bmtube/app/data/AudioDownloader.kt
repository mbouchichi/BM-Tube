package com.bmtube.app.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.io.File

/**
 * Téléchargement audio local pour écoute hors-ligne.
 */
object AudioDownloader {

    private fun getStorageDir(context: Context): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        val bmDir = File(dir, "BM-Tube")
        if (!bmDir.exists()) bmDir.mkdirs()
        return bmDir
    }

    fun enqueueAudioDownload(context: Context, title: String, streamUrl: String): Result<String> {
        return runCatching {
            val safeTitle = title
                .replace(Regex("[^a-zA-Z0-9À-ÿ _-]"), "")
                .trim()
                .take(50)
                .ifEmpty { "audio_${System.currentTimeMillis()}" }
            val fileName = "$safeTitle.m4a"
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(streamUrl))
                .setTitle(title)
                .setDescription("Enregistrement audio BM-Tube")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_MUSIC, "BM-Tube/$fileName")
            dm.enqueue(request)
            fileName
        }
    }

    fun listOfflineTracks(context: Context): List<OfflineTrack> {
        val dir = getStorageDir(context)
        return dir.listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                OfflineTrack(
                    fileName = file.name,
                    title = file.nameWithoutExtension,
                    filePath = file.absolutePath,
                    sizeBytes = file.length()
                )
            }
            ?: emptyList()
    }

    fun deleteTrack(filePath: String): Boolean {
        return runCatching { File(filePath).delete() }.getOrDefault(false)
    }
}
