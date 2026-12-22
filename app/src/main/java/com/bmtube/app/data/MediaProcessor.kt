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
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Téléchargement robuste BM-Tube v5.2 :
 * - Requêtes Range par blocs (1,5 Mo) + Referer/Origin YouTube pour contourner les erreurs 403/throttle de googlevideo
 * - Audio natif (M4A / OPUS) + conversion MP3 160 / 256 / 320 kbps via FFmpegKit (fallback natif si codec absent)
 * - Vidéo HD 480p / 720p / 1080p avec fusion audio + vidéo (-c copy, puis fallback audio AAC)
 * - Sous-titres (.vtt / .srt)
 * - Conservation des titres français et arabes
 */
object MediaProcessor {

    private const val CHUNK_SIZE_BYTES = 1_572_864L // 1.5 MiB

    private val client = OkHttpClient.Builder()
        .readTimeout(90, TimeUnit.SECONDS)
        .connectTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private fun safeName(title: String): String {
        return title
            .replace(Regex("[^\\p{L}\\p{N} _-]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(60)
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

    private fun buildRequest(url: String, rangeHeader: String? = null): Request {
        val builder = Request.Builder()
            .url(url)
            .addHeader("User-Agent", BM_USER_AGENT)
            .addHeader("Accept", "*/*")
            .addHeader("Accept-Language", "fr-MA,fr;q=0.9,ar-MA;q=0.8")
            .addHeader("Origin", "https://www.youtube.com")
            .addHeader("Referer", "https://www.youtube.com/")
        if (rangeHeader != null) {
            builder.addHeader("Range", rangeHeader)
        }
        return builder.build()
    }

    private fun downloadToFile(url: String, target: File) {
        if (url.isBlank()) error("Lien de flux vide")

        // 1) Tentative par blocs Range (évite les coupures et HTTP 403 sur googlevideo.com)
        var totalLength = -1L
        var supportsRange = false
        try {
            val probeReq = buildRequest(url, "bytes=0-0")
            client.newCall(probeReq).execute().use { resp ->
                if (resp.code == 206) {
                    supportsRange = true
                    val contentRange = resp.header("Content-Range")
                    totalLength = contentRange?.substringAfter('/')?.trim()?.toLongOrNull() ?: -1L
                } else if (resp.isSuccessful) {
                    totalLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                }
            }
        } catch (_: Exception) {
            supportsRange = false
        }

        if (supportsRange && totalLength > 0L) {
            target.parentFile?.mkdirs()
            FileOutputStream(target, false).use { out ->
                var start = 0L
                while (start < totalLength) {
                    val end = minOf(start + CHUNK_SIZE_BYTES - 1L, totalLength - 1L)
                    var attempt = 0
                    var ok = false
                    var lastErr: Exception? = null
                    while (attempt < 3 && !ok) {
                        try {
                            val req = buildRequest(url, "bytes=$start-$end")
                            client.newCall(req).execute().use { resp ->
                                if (!resp.isSuccessful && resp.code != 206) {
                                    throw IOException("HTTP ${resp.code}")
                                }
                                val body = resp.body ?: throw IOException("Réponse vide")
                                body.byteStream().copyTo(out)
                                ok = true
                            }
                        } catch (e: Exception) {
                            lastErr = e
                            attempt++
                        }
                    }
                    if (!ok) {
                        target.delete()
                        throw lastErr ?: IOException("Téléchargement interrompu")
                    }
                    start = end + 1L
                }
            }
            if (target.length() > 0L) return
        }

        // 2) Fallback : téléchargement direct avec 2 tentatives
        var attempt = 0
        var lastError: Exception? = null
        while (attempt < 2) {
            try {
                target.parentFile?.mkdirs()
                client.newCall(buildRequest(url)).execute().use { resp ->
                    if (!resp.isSuccessful) error("Erreur HTTP ${resp.code}")
                    val body = resp.body ?: error("Flux vide")
                    target.outputStream().use { out ->
                        body.byteStream().copyTo(out)
                    }
                }
                if (target.length() > 0L) return
                throw IOException("Fichier téléchargé vide")
            } catch (e: Exception) {
                target.delete()
                lastError = e
                attempt++
            }
        }
        throw lastError ?: IOException("Échec du téléchargement")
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
                val ext = option.format.lowercase().ifBlank { "m4a" }
                val out = File(musicDir, "$baseName.$ext")
                downloadToFile(option.streamUrl, out)
                out
            } else {
                val temp = File(context.cacheDir, "tmp_${System.currentTimeMillis()}.m4a")
                val outMp3 = File(musicDir, "${baseName}_${option.bitrateKbps}k.mp3")
                try {
                    downloadToFile(option.streamUrl, temp)
                    val cmd = "-y -i \"${temp.absolutePath}\" -vn -c:a libmp3lame -b:a ${option.bitrateKbps}k \"${outMp3.absolutePath}\""
                    val session = FFmpegKit.execute(cmd)
                    if (ReturnCode.isSuccess(session.returnCode) && outMp3.exists() && outMp3.length() > 0L) {
                        outMp3
                    } else {
                        // Si la conversion MP3 échoue (ex. encodeur indisponible), sauvegarder le flux audio natif lisible hors-ligne
                        outMp3.delete()
                        val fallback = File(musicDir, "$baseName.m4a")
                        temp.copyTo(fallback, overwrite = true)
                        fallback
                    }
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

                    val copyCmd = "-y -i \"${vTemp.absolutePath}\" -i \"${aTemp.absolutePath}\" -map 0:v:0 -map 1:a:0 -c copy -shortest \"${out.absolutePath}\""
                    val copySession = FFmpegKit.execute(copyCmd)
                    if (ReturnCode.isSuccess(copySession.returnCode) && out.exists() && out.length() > 0L) {
                        out
                    } else {
                        // Second essai en ré-encodant uniquement l'audio en AAC (compatible MP4)
                        val aacCmd = "-y -i \"${vTemp.absolutePath}\" -i \"${aTemp.absolutePath}\" -map 0:v:0 -map 1:a:0 -c:v copy -c:a aac -b:a 192k -shortest \"${out.absolutePath}\""
                        val aacSession = FFmpegKit.execute(aacCmd)
                        if (ReturnCode.isSuccess(aacSession.returnCode) && out.exists() && out.length() > 0L) {
                            out
                        } else {
                            out.delete()
                            val detail = aacSession.output?.takeLast(80)?.trim().orEmpty()
                            error("Fusion impossible${if (detail.isNotBlank()) " : $detail" else ""}")
                        }
                    }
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
