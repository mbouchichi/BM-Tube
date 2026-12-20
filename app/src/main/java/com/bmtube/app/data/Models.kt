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
    val videoStreamUrl: String?,
    val relatedItems: List<VideoItem>
)
