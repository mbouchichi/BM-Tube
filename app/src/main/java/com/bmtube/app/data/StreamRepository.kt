package com.bmtube.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as ExtractorRequest
import org.schabi.newpipe.extractor.downloader.Response as ExtractorResponse
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.TimeUnit

private class OkHttpDownloader : Downloader() {
    private val defaultUserAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"

    private val client = OkHttpClient.Builder()
        .readTimeout(30, TimeUnit.SECONDS)
        .connectTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    override fun execute(request: ExtractorRequest): ExtractorResponse {
        val builder = Request.Builder().url(request.url())
        var hasUserAgent = false
        request.headers().forEach { (key, values) ->
            if (key.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
            values.forEach { value -> builder.addHeader(key, value) }
        }
        if (!hasUserAgent) {
            builder.addHeader("User-Agent", defaultUserAgent)
        }
        val body = request.dataToSend()?.toRequestBody()
        builder.method(request.httpMethod(), if (request.httpMethod() == "POST") body else null)

        client.newCall(builder.build()).execute().use { resp ->
            val headers = resp.headers.toMultimap()
            val responseBody = resp.body?.string().orEmpty()
            return ExtractorResponse(
                resp.code,
                resp.message,
                headers,
                responseBody,
                resp.request.url.toString()
            )
        }
    }
}

object StreamRepository {
    @Volatile
    private var initialized = false

    private fun ensureInit() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    NewPipe.init(
                        OkHttpDownloader(),
                        Localization("fr", "MA"),
                        ContentCountry("MA")
                    )
                    initialized = true
                }
            }
        }
    }

    private fun StreamInfoItem.toVideoItem(): VideoItem {
        return VideoItem(
            id = url.substringAfter("v=").substringBefore("&").ifBlank { url.hashCode().toString() },
            title = name.orEmpty(),
            channelName = uploaderName.orEmpty(),
            channelUrl = uploaderUrl.orEmpty(),
            viewsText = if (viewCount > 0) formatViews(viewCount) else "",
            durationSec = duration.coerceAtLeast(0),
            url = url,
            thumbnailUrl = thumbnails.maxByOrNull { it.width }?.url.orEmpty()
        )
    }

    suspend fun searchVideos(query: String): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val extractor = ServiceList.YouTube.getSearchExtractor(query)
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .take(25)
                .map { it.toVideoItem() }
        }
    }

    suspend fun fetchTrendingMorocco(): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val kiosk = ServiceList.YouTube.kioskList.defaultKioskExtractor
            kiosk.fetchPage()
            kiosk.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .take(25)
                .map { it.toVideoItem() }
        }.recoverCatching {
            // Repli propre si le flux Tendances est indisponible
            searchVideos("tendances maroc musique").getOrThrow()
        }
    }

    suspend fun fetchChannelVideos(channelUrl: String): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val channel = ServiceList.YouTube.getChannelExtractor(channelUrl)
            channel.fetchPage()
            val firstTab = channel.tabs.firstOrNull() ?: return@runCatching emptyList()
            val tabExtractor = ServiceList.YouTube.getChannelTabExtractor(firstTab)
            tabExtractor.fetchPage()
            tabExtractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .take(20)
                .map { it.toVideoItem() }
        }
    }

    suspend fun resolveStream(videoUrl: String): Result<ResolvedStream> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
            val chosenAudio = info.audioStreams
                .filter { it.format?.suffix.equals("m4a", ignoreCase = true) || it.format?.mimeType?.contains("mp4", ignoreCase = true) == true }
                .maxByOrNull { it.averageBitrate }
                ?: info.audioStreams.maxByOrNull { it.averageBitrate }
            val bestAudio = chosenAudio?.content
            val audioExt = chosenAudio?.format?.suffix?.lowercase()?.takeIf { it.isNotBlank() } ?: "m4a"
            val bestMuxedVideo = info.videoStreams
                .filter { it.height <= 1080 }
                .maxByOrNull { it.height }
                ?.content
            val bestVideoWithSound = bestMuxedVideo
                ?: info.hlsUrl?.takeIf { it.isNotBlank() }
                ?: info.dashMpdUrl?.takeIf { it.isNotBlank() }

            val related = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .take(15)
                .map { it.toVideoItem() }

            ResolvedStream(
                title = info.name.orEmpty(),
                channelName = info.uploaderName.orEmpty(),
                channelUrl = info.uploaderUrl.orEmpty(),
                durationSec = info.duration.coerceAtLeast(0),
                thumbnailUrl = info.thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
                audioStreamUrl = bestAudio ?: bestVideoWithSound,
                audioExt = audioExt,
                videoStreamUrl = bestVideoWithSound ?: bestAudio,
                relatedItems = related
            )
        }
    }

    private fun formatViews(count: Long): String {
        return when {
            count >= 1_000_000 -> String.format("%.1f M vues", count / 1_000_000.0)
            count >= 1_000 -> String.format("%.0f k vues", count / 1_000.0)
            else -> "$count vues"
        }
    }

    fun formatDuration(sec: Long): String {
        if (sec <= 0) return ""
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
        else String.format("%d:%02d", m, s)
    }
}
