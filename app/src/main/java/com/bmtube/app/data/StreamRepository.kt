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
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.TimeUnit

private class OkHttpDownloader : Downloader() {
    private val client = OkHttpClient.Builder()
        .readTimeout(30, TimeUnit.SECONDS)
        .connectTimeout(20, TimeUnit.SECONDS)
        .build()

    override fun execute(request: ExtractorRequest): ExtractorResponse {
        val builder = Request.Builder().url(request.url())
        request.headers().forEach { (key, values) ->
            values.forEach { value -> builder.addHeader(key, value) }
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
                    NewPipe.init(OkHttpDownloader())
                    initialized = true
                }
            }
        }
    }

    suspend fun searchVideos(query: String): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val extractor = ServiceList.YouTube.getSearchExtractor(query)
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .take(25)
                .map { item ->
                    VideoItem(
                        id = item.url.substringAfter("v=").substringBefore("&"),
                        title = item.name.orEmpty(),
                        channelName = item.uploaderName.orEmpty(),
                        viewsText = if (item.viewCount > 0) formatViews(item.viewCount) else "",
                        durationSec = item.duration.coerceAtLeast(0),
                        url = item.url,
                        thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url.orEmpty()
                    )
                }
        }
    }

    suspend fun resolveStream(videoUrl: String): Result<ResolvedStream> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
            val bestAudio = info.audioStreams
                .maxByOrNull { it.averageBitrate }
                ?.content
            val bestVideo = info.videoStreams
                .filter { it.height <= 1080 }
                .maxByOrNull { it.height }
                ?.content

            ResolvedStream(
                title = info.name.orEmpty(),
                channelName = info.uploaderName.orEmpty(),
                durationSec = info.duration.coerceAtLeast(0),
                thumbnailUrl = info.thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
                audioStreamUrl = bestAudio,
                videoStreamUrl = bestVideo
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
}
