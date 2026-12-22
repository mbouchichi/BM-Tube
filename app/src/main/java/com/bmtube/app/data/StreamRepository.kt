package com.bmtube.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

const val BM_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"

private class OkHttpDownloader : Downloader() {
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
            if (key.equals("Accept-Language", ignoreCase = true)) return@forEach
            values.forEach { value -> builder.addHeader(key, value) }
        }
        if (!hasUserAgent) {
            builder.addHeader("User-Agent", BM_USER_AGENT)
        }
        builder.addHeader("Accept-Language", "fr-MA,fr;q=0.9,ar-MA;q=0.8,ar;q=0.7")

        val rawBytes = request.dataToSend()
        val patchedBytes = if (rawBytes != null && request.url().contains("youtubei/v1/")) {
            val hlRegex = Regex("\"hl\"\\s*:\\s*\"en(?:-[A-Z]{2})?\"")
            val glRegex = Regex("\"gl\"\\s*:\\s*\"(?:US|GB)\"")
            val json = String(rawBytes, Charsets.UTF_8)
                .replace(hlRegex, "\"hl\":\"fr\"")
                .replace(glRegex, "\"gl\":\"MA\"")
            json.toByteArray(Charsets.UTF_8)
        } else {
            rawBytes
        }
        val body = patchedBytes?.toRequestBody()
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
                        Localization("fr", "FR"),
                        ContentCountry("MA")
                    )
                    initialized = true
                }
            }
        }
    }

    private fun StreamInfoItem.toVideoItem(): VideoItem {
        val avatar = runCatching { uploaderAvatars.maxByOrNull { it.width }?.url.orEmpty() }.getOrDefault("")
        val uploadDate = runCatching { textualUploadDate.orEmpty() }.getOrDefault("")
        return VideoItem(
            id = url.substringAfter("v=").substringBefore("&").ifBlank { url.hashCode().toString() },
            title = name.orEmpty(),
            channelName = uploaderName.orEmpty(),
            channelUrl = uploaderUrl.orEmpty(),
            uploaderAvatarUrl = avatar,
            uploadDateText = uploadDate,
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

    private fun diversify(items: List<VideoItem>, maxPerChannel: Int = 2, limit: Int = 28): List<VideoItem> {
        val seenIds = mutableSetOf<String>()
        val channelCounts = mutableMapOf<String, Int>()
        val result = mutableListOf<VideoItem>()
        for (item in items) {
            if (item.id in seenIds) continue
            val chKey = item.channelName.trim().lowercase().ifBlank { item.id }
            val count = channelCounts.getOrDefault(chKey, 0)
            if (count >= maxPerChannel) continue
            seenIds.add(item.id)
            channelCounts[chKey] = count + 1
            result.add(item)
            if (result.size >= limit) break
        }
        return result
    }

    private val moroccanPools = listOf(
        "musique marocaine hits 2026",
        "rap marocain nouveau 2026",
        "chaabi rai marocain mix",
        "pop marocaine clips officiels"
    )
    private val intlPools = listOf(
        "hits français internationaux 2026",
        "top chansons pop 2026",
        "musique latine afrobeat 2026",
        "classic hits remix 2026"
    )
    private val chillPools = listOf(
        "chill lounge acoustic music mix",
        "lofi study relax beats",
        "jazz cafe smooth music",
        "deep house sunset mix"
    )
    private val energyPools = listOf(
        "afro house pop dance 2026",
        "electro club hits 2026",
        "hip hop rnb playlist 2026",
        "workout energy music mix"
    )

    suspend fun fetchDiverseForYouFeed(
        lastSearch: String = "",
        forceShuffle: Boolean = false
    ): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val queries = mutableListOf(
                if (forceShuffle) moroccanPools.random() else moroccanPools.first(),
                if (forceShuffle) intlPools.random() else intlPools.first(),
                if (forceShuffle) chillPools.random() else chillPools.first(),
                if (forceShuffle) energyPools.random() else energyPools.first()
            )
            val cleanedLast = lastSearch.trim()
            if (cleanedLast.isNotBlank() && cleanedLast.length >= 3 && !forceShuffle) {
                queries.add(cleanedLast)
            }

            val buckets = queries.map { q ->
                async {
                    val items = searchVideos(q).getOrDefault(emptyList())
                    val ordered = if (forceShuffle) items.shuffled() else items
                    val cap = if (q == cleanedLast) 2 else 7
                    diversify(ordered, maxPerChannel = 1, limit = cap)
                }
            }.awaitAll()

            // Interleave round-robin so every 4-row column mixes different genres & channels
            val interleaved = mutableListOf<VideoItem>()
            val maxLen = buckets.maxOfOrNull { it.size } ?: 0
            for (i in 0 until maxLen) {
                for (b in buckets) {
                    if (i < b.size) interleaved.add(b[i])
                }
            }
            val finalList = diversify(interleaved, maxPerChannel = 2, limit = 28)
            if (forceShuffle) finalList.shuffled() else finalList
        }
    }

    suspend fun fetchMoodFeed(mood: String, forceShuffle: Boolean = false): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        when (mood) {
            "Tendances Maroc" -> fetchTrendingMorocco()
            "Podcasts" -> searchVideos("podcast maroc francais business tech")
            "Énergie" -> searchVideos("musique energie hit 2026 maroc")
            "Bonne humeur" -> searchVideos("bonne humeur feel good music")
            "Détente" -> searchVideos("musique detente chill acoustique")
            "Sport" -> searchVideos("workout music cardio gym mix")
            "Pour la route" -> searchVideos("road trip driving music mix")
            "Fête" -> searchVideos("party club dance mix")
            "Concentration" -> searchVideos("focus lofi study music")
            "Romance" -> searchVideos("chansons romantiques amour")
            "Triste" -> searchVideos("musique triste calme piano")
            "Sommeil" -> searchVideos("sleep ambient calm rain music")
            "Concerts" -> searchVideos("concert live complet maroc")
            else -> fetchDiverseForYouFeed()
        }.map { list -> diversify(if (forceShuffle) list.shuffled() else list, maxPerChannel = 2, limit = 25) }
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

    private fun estimateBytes(durationSec: Long, kbps: Int): Long {
        if (durationSec <= 0L || kbps <= 0) return 0L
        return (durationSec * kbps * 1000L) / 8L
    }

    suspend fun resolveStream(videoUrl: String): Result<ResolvedStream> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
            val dur = info.duration.coerceAtLeast(0)

            // Choix du meilleur flux audio natif (M4A prioritaire pour compatibilité universelle)
            val sortedAudio = info.audioStreams.sortedByDescending { it.averageBitrate }
            val bestM4a = sortedAudio.firstOrNull {
                it.format?.suffix.equals("m4a", ignoreCase = true) ||
                    it.format?.mimeType?.contains("mp4", ignoreCase = true) == true
            }
            val chosenAudio = bestM4a ?: sortedAudio.firstOrNull()
            val bestAudioUrl = chosenAudio?.content
            val audioExt = chosenAudio?.format?.suffix?.lowercase()?.takeIf { it.isNotBlank() } ?: "m4a"

            // Options de téléchargement AUDIO (M4A/OPUS natif + conversions MP3 320/256/160 kbps)
            val audioOpts = mutableListOf<AudioOption>()
            sortedAudio.take(2).forEach { a ->
                val ext = a.format?.suffix?.uppercase()?.ifBlank { "M4A" } ?: "M4A"
                val br = a.averageBitrate.coerceAtLeast(64)
                audioOpts += AudioOption(
                    label = "$ext $br kbps",
                    format = ext.lowercase(),
                    bitrateKbps = br,
                    estimatedSizeBytes = estimateBytes(dur, br),
                    streamUrl = a.content,
                    needsMp3Transcode = false
                )
            }
            if (!bestAudioUrl.isNullOrBlank()) {
                listOf(320, 256, 160).forEach { br ->
                    audioOpts += AudioOption(
                        label = "MP3 $br kbps",
                        format = "mp3",
                        bitrateKbps = br,
                        estimatedSizeBytes = estimateBytes(dur, br),
                        streamUrl = bestAudioUrl,
                        needsMp3Transcode = true
                    )
                }
            }

            // Options de résolution VIDÉO (muxés + flux adaptatifs fusionnés audio+vidéo pour 480p/720p/1080p HD)
            val videoByHeight = linkedMapOf<Int, VideoOption>()
            info.videoStreams
                .filter { it.height in 144..1080 }
                .sortedByDescending { it.height }
                .forEach { v ->
                    val h = v.height
                    if (!videoByHeight.containsKey(h)) {
                        val approxKbps = when {
                            h >= 1080 -> 3800
                            h >= 720 -> 2000
                            h >= 480 -> 1000
                            h >= 360 -> 600
                            h >= 240 -> 350
                            else -> 200
                        }
                        videoByHeight[h] = VideoOption(
                            label = if (h >= 720) "${h}p HD" else "${h}p",
                            height = h,
                            format = v.format?.suffix?.lowercase()?.ifBlank { "mp4" } ?: "mp4",
                            estimatedSizeBytes = estimateBytes(dur, approxKbps),
                            videoUrl = v.content,
                            audioUrl = null,
                            needsMerge = false
                        )
                    }
                }
            info.videoOnlyStreams
                .filter { it.height in 144..1080 && (it.format?.suffix.equals("mp4", true) || it.format?.mimeType?.contains("mp4", true) == true) }
                .sortedByDescending { it.height }
                .forEach { v ->
                    val h = v.height
                    if (!videoByHeight.containsKey(h) && !bestAudioUrl.isNullOrBlank()) {
                        val approxKbps = when {
                            h >= 1080 -> 4000
                            h >= 720 -> 2100
                            h >= 480 -> 1100
                            h >= 360 -> 650
                            h >= 240 -> 380
                            else -> 220
                        }
                        videoByHeight[h] = VideoOption(
                            label = if (h >= 720) "${h}p HD" else "${h}p",
                            height = h,
                            format = "mp4",
                            estimatedSizeBytes = estimateBytes(dur, approxKbps),
                            videoUrl = v.content,
                            audioUrl = bestAudioUrl,
                            needsMerge = true
                        )
                    }
                }

            val videoOpts = videoByHeight.values.sortedByDescending { it.height }

            // Meilleur flux direct pour la lecture immédiate
            val bestMuxedVideo = info.videoStreams
                .filter { it.height <= 1080 }
                .maxByOrNull { it.height }
                ?.content
            val bestVideoWithSound = bestMuxedVideo
                ?: info.hlsUrl?.takeIf { it.isNotBlank() }
                ?: info.dashMpdUrl?.takeIf { it.isNotBlank() }

            // Sous-titres disponibles (fr/en/ar en priorité)
            val subs = runCatching {
                info.subtitles.mapNotNull { st ->
                    val u = st.content ?: return@mapNotNull null
                    val code = st.languageTag.orEmpty().ifBlank { "und" }
                    SubtitleOption(
                        languageCode = code,
                        displayName = if (st.isAutoGenerated) "$code (auto)" else code,
                        url = u,
                        formatExt = st.format?.suffix?.lowercase()?.ifBlank { "vtt" } ?: "vtt",
                        isAutoGenerated = st.isAutoGenerated
                    )
                }.distinctBy { it.languageCode + it.isAutoGenerated }
            }.getOrDefault(emptyList())

            val related = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .take(15)
                .map { it.toVideoItem() }

            val uploaderAvatar = runCatching { info.uploaderAvatars.maxByOrNull { it.width }?.url.orEmpty() }.getOrDefault("")
            val uploadDate = runCatching { info.textualUploadDate.orEmpty() }.getOrDefault("")
            val viewsStr = if (info.viewCount > 0) formatViews(info.viewCount) else ""

            ResolvedStream(
                title = info.name.orEmpty(),
                channelName = info.uploaderName.orEmpty(),
                channelUrl = info.uploaderUrl.orEmpty(),
                uploaderAvatarUrl = uploaderAvatar,
                uploadDateText = uploadDate,
                viewsText = viewsStr,
                durationSec = dur,
                thumbnailUrl = info.thumbnails.maxByOrNull { it.width }?.url.orEmpty(),
                audioStreamUrl = bestAudioUrl ?: bestVideoWithSound,
                audioExt = audioExt,
                videoStreamUrl = bestVideoWithSound ?: bestAudioUrl,
                audioOptions = audioOpts,
                videoOptions = videoOpts,
                subtitleOptions = subs,
                relatedItems = related
            )
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 100) String.format("%.0f Mo", mb) else String.format("%.1f Mo", mb)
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
