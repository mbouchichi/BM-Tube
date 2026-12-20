package com.bmtube.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
    sleepMinutesRemaining: Int,
    relatedVideos: List<VideoItem>,
    onMinimize: () -> Unit,
    onRetry: () -> Unit,
    onToggleAudioVideo: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onDownloadAudio: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onEnterPip: () -> Unit,
    onPlayRelated: (VideoItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BmBackground)
    ) {
        // Zone vidéo / audio 16:9
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (isLoadingStream) {
                CircularProgressIndicator(color = BmRed, modifier = Modifier.size(36.dp))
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
                        colors = ButtonDefaults.buttonColors(containerColor = BmRed)
                    ) {
                        Text("Réessayer", color = Color.White, fontSize = 12.sp)
                    }
                }
            } else if (audioOnly || video.isOffline) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = BmEmerald,
                        modifier = Modifier.size(46.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (video.isOffline) "Lecture hors-ligne" else "Mode audio seul actif",
                        color = BmEmerald,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isPlaying) "Lecture en cours • écran éteint compatible" else "En pause",
                        color = BmTextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    IconButton(
                        onClick = {
                            if (isPlaying) controller?.pause() else controller?.play()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .background(BmEmerald.copy(alpha = 0.2f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Lecture / Pause",
                            tint = Color.White
                        )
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

            // Bouton réduire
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

            // Bouton fenêtre flottante (PiP) en mode vidéo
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

        // Infos + boutons d'action + vidéos suivantes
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
                // Barre d'actions compacte
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isLiked,
                        onClick = onToggleLike,
                        label = { Text(if (isLiked) "Aimé" else "J'aime", fontSize = 11.sp) },
                        leadingIcon = {
                            Icon(Icons.Rounded.ThumbUp, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                    )

                    FilterChip(
                        selected = isSubscribed,
                        onClick = onToggleSubscribe,
                        label = { Text(if (isSubscribed) "Abonné" else "S'abonner", fontSize = 11.sp) }
                    )

                    if (!video.isOffline) {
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
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!video.isOffline) {
                        AssistChip(
                            onClick = onDownloadAudio,
                            label = { Text("Télécharger audio", fontSize = 11.sp) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Download, contentDescription = null, tint = BmSky, modifier = Modifier.size(15.dp))
                            }
                        )
                    }

                    AssistChip(
                        onClick = onCycleSleepTimer,
                        label = {
                            Text(
                                text = if (sleepMinutesRemaining > 0) "Veille : ${sleepMinutesRemaining} min" else "Minuteur",
                                fontSize = 11.sp
                            )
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

            if (relatedVideos.isNotEmpty()) {
                item {
                    HorizontalDivider(color = BmSurfaceAlt)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "À suivre",
                        color = BmTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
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
