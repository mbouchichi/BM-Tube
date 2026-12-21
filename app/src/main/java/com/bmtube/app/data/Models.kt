package com.bmtube.app.data

data class VideoItem(
    val id: String,
    val title: String,
    val channelName: String,
    val channelUrl: String = "",
    val viewsText: String = "",
    val durationSec: Long = 0,
    val url: String = "",
    val thumbnailUrl: String = "",
    val isOffline: Boolean = false,
    val localPath: String = ""
)

data class ChannelSubscription(
    val name: String,
    val url: String
)

data class LocalPlaylist(
    val id: String,
    val name: String,
    val items: List<VideoItem>
)

data class ResumeEntry(
    val video: VideoItem,
    val positionMs: Long,
    val updatedAt: Long
)

data class OfflineTrack(
    val fileName: String,
    val title: String,
    val filePath: String,
    val sizeBytes: Long
)

data class ResolvedStream(
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val durationSec: Long,
    val thumbnailUrl: String,
    val audioStreamUrl: String?,
    val audioExt: String = "m4a",
    val videoStreamUrl: String?,
    val relatedItems: List<VideoItem>
)

data class UpdateCheckResult(
    val latestVersion: String,
    val releaseUrl: String,
    val isNewer: Boolean
)
