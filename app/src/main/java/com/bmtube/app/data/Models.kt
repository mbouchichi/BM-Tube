package com.bmtube.app.data

data class VideoItem(
    val id: String,
    val title: String,
    val channelName: String,
    val viewsText: String,
    val durationSec: Long,
    val url: String,
    val thumbnailUrl: String = ""
)

data class ResolvedStream(
    val title: String,
    val channelName: String,
    val durationSec: Long,
    val thumbnailUrl: String,
    val audioStreamUrl: String?,
    val videoStreamUrl: String?
)
