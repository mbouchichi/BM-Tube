package com.bmtube.app.data

import android.content.Context
import android.os.Environment
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Téléchargement avancé BM-Tube v4.0 :
 * - Audio natif (M4A / OPUS)
 * - Conversion MP3 160 / 256 / 320 kbps via FFmpegKit
 * - Vidéo HD 480p / 720p / 1080p avec fusion audio + vidéo sans ré-encodage
 * - Sous-titres (.vtt / .srt)
 */
object MediaProcessor {

    private val client = OkHttpClient.Builder()
        .readTimeout(120, TimeUnit.SECONDS)
        .connectTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun safeName(title: String): String {
        return title
            .replace(Regex("[^a-zA-Z0-9À-ÿ _-]"), "")
            .trim()
            .take(50)
            .ifEmpty { "media_${System.currentTimeMillis()}" }
    }

    private fun getMusicDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        return File(base, "BM-Tube").apply { if (!exists()) mkdirs() }
    }

    private fun getVideoDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        return File(base, "BM-Tube").apply { if (!exists()) mkdirs() }
    }

    private fun downloadToFile(url: String, target: File) {
        val req = Request.Builder()
            .url(url)
            .addHeader("User-Agent", BM_USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Erreur réseau (${resp.code})")
            val body = resp.body ?: error("Flux vide")
            target.outputStream().use { out ->
                body.byteStream().copyTo(out)
            }
        }
    }

    suspend fun downloadAudioOption(
        context: Context,
        title: String,
        option: AudioOption
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val baseName = safeName(title)
            val musicDir = getMusicDir(context)
            if (!option.needsMp3Transcode) {
                val out = File(musicDir, "$baseName.${option.format}")
                downloadToFile(option.streamUrl, out)
                out
            } else {
                val temp = File(context.cacheDir, "tmp_${System.currentTimeMillis()}.src")
                val out = File(musicDir, "${baseName}_${option.bitrateKbps}k.mp3")
                try {
                    downloadToFile(option.streamUrl, temp)
                    val cmd = "-y -i \"${temp.absolutePath}\" -vn -c:a libmp3lame -b:a ${option.bitrateKbps}k \"${out.absolutePath}\""
                    val session = FFmpegKit.execute(cmd)
                    if (!ReturnCode.isSuccess(session.returnCode)) {
                        error("Échec de conversion MP3")
                    }
                    out
                } finally {
                    temp.delete()
                }
            }
        }
    }

    suspend fun downloadVideoOption(
        context: Context,
        title: String,
        option: VideoOption
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val baseName = "${safeName(title)}_${option.height}p"
            val videoDir = getVideoDir(context)
            val out = File(videoDir, "$baseName.mp4")

            if (!option.needsMerge || option.audioUrl.isNullOrBlank()) {
                downloadToFile(option.videoUrl, out)
                out
            } else {
                val vTemp = File(context.cacheDir, "tmp_v_${System.currentTimeMillis()}.mp4")
                val aTemp = File(context.cacheDir, "tmp_a_${System.currentTimeMillis()}.m4a")
                try {
                    downloadToFile(option.videoUrl, vTemp)
                    downloadToFile(option.audioUrl, aTemp)
                    val cmd = "-y -i \"${vTemp.absolutePath}\" -i \"${aTemp.absolutePath}\" -c copy \"${out.absolutePath}\""
                    val session = FFmpegKit.execute(cmd)
                    if (!ReturnCode.isSuccess(session.returnCode)) {
                        error("Échec de fusion audio + vidéo")
                    }
                    out
                } finally {
                    vTemp.delete()
                    aTemp.delete()
                }
            }
        }
    }

    suspend fun downloadSubtitle(
        context: Context,
        title: String,
        option: SubtitleOption
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = getVideoDir(context)
            val out = File(dir, "${safeName(title)}.${option.languageCode}.${option.formatExt}")
            downloadToFile(option.url, out)
            out
        }
    }

    fun listAllOfflineMedia(context: Context): List<OfflineTrack> {
        val audio = getMusicDir(context).listFiles().orEmpty()
            .filter { it.isFile && it.length() > 0L }
            .map { OfflineTrack(it.name, it.nameWithoutExtension, it.absolutePath, it.length(), isVideo = false) }
        val videos = getVideoDir(context).listFiles().orEmpty()
            .filter { it.isFile && it.length() > 0L && it.extension.lowercase() in listOf("mp4", "mkv", "webm") }
            .map { OfflineTrack(it.name, it.nameWithoutExtension, it.absolutePath, it.length(), isVideo = true) }
        return (videos + audio).sortedByDescending { File(it.filePath).lastModified() }
    }
}
