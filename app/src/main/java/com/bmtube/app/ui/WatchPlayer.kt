package com.bmtube.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.session.MediaController
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.bmtube.app.data.StreamRepository
import com.bmtube.app.data.VideoItem
import com.bmtube.app.ui.theme.*

@Composable
fun WatchPlayerScreen(
    video: VideoItem,
    controller: MediaController?,
    audioOnly: Boolean,
    isPlaying: Boolean,
    isLoadingStream: Boolean,
    playerError: String?,
    isLiked: Boolean,
    isSubscribed: Boolean,
    repeatOne: Boolean,
    playbackSpeed: Float,
    sleepMinutesRemaining: Int,
    relatedVideos: List<VideoItem>,
    onMinimize: () -> Unit,
    onRetry: () -> Unit,
    onToggleAudioVideo: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onToggleRepeat: () -> Unit,
    onCycleSpeed: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownloadAudio: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onEnterPip: () -> Unit,
    onPlayRelated: (VideoItem) -> Unit,
    canPrevious: Boolean = false,
    canNext: Boolean = false,
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {}
) {
    val bg = MaterialTheme.colorScheme.background
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (isLoadingStream) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(36.dp))
            } else if (playerError != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = playerError,
                        color = BmTextPrimary,
                        fontSize = 12.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = accent)
                    ) {
                        Text("Réessayer", color = Color.White, fontSize = 12.sp)
                    }
                }
            } else if (audioOnly || video.isOffline) {
                // Grande pochette tamisée en fond + contrôles audio épurés
                if (video.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.25f
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = BmEmerald,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (video.isOffline) "Lecture hors-ligne" else "Mode audio seul",
                        color = BmEmerald,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onPrevious,
                            enabled = canPrevious,
                            modifier = Modifier.size(38.dp).background(Color.Black.copy(alpha = if (canPrevious) 0.55f else 0.25f), CircleShape)
                        ) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Précédent",
                                tint = if (canPrevious) Color.White else Color.White.copy(alpha = 0.4f)
                            )
                        }
                        IconButton(
                            onClick = { controller?.seekTo((controller.currentPosition - 10_000L).coerceAtLeast(0L)) },
                            modifier = Modifier.size(36.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        ) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = Color.White)
                        }
                        IconButton(
                            onClick = { if (isPlaying) controller?.pause() else controller?.play() },
                            modifier = Modifier.size(52.dp).background(BmEmerald.copy(alpha = 0.9f), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Lecture / Pause",
                                tint = Color.Black,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        IconButton(
                            onClick = { controller?.seekTo((controller.currentPosition + 10_000L)) },
                            modifier = Modifier.size(36.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        ) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = Color.White)
                        }
                        IconButton(
                            onClick = onNext,
                            enabled = canNext,
                            modifier = Modifier.size(38.dp).background(Color.Black.copy(alpha = if (canNext) 0.55f else 0.25f), CircleShape)
                        ) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Suivant",
                                tint = if (canNext) Color.White else Color.White.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            } else if (controller != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = controller
                            useController = true
                        }
                    },
                    update = { it.player = controller },
                    modifier = Modifier.fillMaxSize()
                )
            }

            IconButton(
                onClick = onMinimize,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(34.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
            ) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Réduire", tint = Color.White)
            }

            if (!audioOnly && !video.isOffline) {
                IconButton(
                    onClick = onEnterPip,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(34.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Mini-fenêtre", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = video.title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                val meta = buildString {
                    append(video.channelName.ifBlank { "Chaîne" })
                    if (video.viewsText.isNotBlank()) append(" • ${video.viewsText}")
                    append(" • Sans publicité")
                }
                Text(meta, color = BmTextSecondary, fontSize = 12.sp)
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = isLiked,
                            onClick = onToggleLike,
                            label = { Text(if (isLiked) "Aimé" else "J'aime", fontSize = 11.sp) },
                            leadingIcon = { Icon(Icons.Rounded.ThumbUp, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = isSubscribed,
                            onClick = onToggleSubscribe,
                            label = { Text(if (isSubscribed) "Abonné" else "S'abonner", fontSize = 11.sp) }
                        )
                    }
                    if (!video.isOffline) {
                        item {
                            AssistChip(
                                onClick = onToggleAudioVideo,
                                label = { Text(if (audioOnly) "Audio" else "Vidéo", fontSize = 11.sp) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (audioOnly) Icons.Rounded.Headphones else Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = if (audioOnly) BmEmerald else BmSky,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = onAddToPlaylist,
                                label = { Text("Playlist", fontSize = 11.sp) },
                                leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = onDownloadAudio,
                                label = { Text("Télécharger", fontSize = 11.sp) },
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, tint = BmSky, modifier = Modifier.size(15.dp)) }
                            )
                        }
                    }
                    item {
                        AssistChip(
                            onClick = onCycleSpeed,
                            label = { Text("${playbackSpeed}×", fontSize = 11.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = repeatOne,
                            onClick = onToggleRepeat,
                            label = { Text("Boucle", fontSize = 11.sp) },
                            leadingIcon = { Icon(Icons.Rounded.RepeatOne, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onCycleSleepTimer,
                            label = {
                                Text(if (sleepMinutesRemaining > 0) "Veille ${sleepMinutesRemaining}m" else "Minuteur", fontSize = 11.sp)
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Bedtime,
                                    contentDescription = null,
                                    tint = if (sleepMinutesRemaining > 0) BmEmerald else BmTextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        )
                    }
                }
            }

            if (relatedVideos.isNotEmpty()) {
                item {
                    HorizontalDivider(color = BmSurfaceAlt)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("À suivre", color = BmTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                items(relatedVideos, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPlayRelated(item) }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .width(124.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BmSurface)
                        ) {
                            AsyncImage(
                                model = item.thumbnailUrl,
                                contentDescription = item.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            val dur = StreamRepository.formatDuration(item.durationSec)
                            if (dur.isNotBlank()) {
                                Text(
                                    text = dur,
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${item.channelName} ${if (item.viewsText.isNotBlank()) "• ${item.viewsText}" else ""}",
                                color = BmTextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
