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
import androidx.compose.runtime.*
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
import com.bmtube.app.data.*
import com.bmtube.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchPlayerScreen(
    video: VideoItem,
    stream: ResolvedStream?,
    controller: MediaController?,
    audioOnly: Boolean,
    selectedQualityLabel: String,
    isPlaying: Boolean,
    isLoadingStream: Boolean,
    isDownloading: Boolean,
    playerError: String?,
    isLiked: Boolean,
    isSubscribed: Boolean,
    shuffleEnabled: Boolean,
    repeatOne: Boolean,
    playbackSpeed: Float,
    sleepMinutesRemaining: Int,
    relatedVideos: List<VideoItem>,
    onMinimize: () -> Unit,
    onRetry: () -> Unit,
    onToggleAudioVideo: () -> Unit,
    onSelectQuality: (String, VideoOption?) -> Unit,
    onToggleLike: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onCycleSpeed: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownloadAudioOption: (AudioOption) -> Unit,
    onDownloadVideoOption: (VideoOption) -> Unit,
    onDownloadSubtitleOption: (SubtitleOption) -> Unit,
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
    var showQualityMenu by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
    ) {
        // Barre supérieure façon YouTube Music : Réduire | Chanson / Vidéo | Résolution | Télécharger
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onMinimize) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Réduire", tint = Color.White)
            }

            if (!video.isOffline) {
                Surface(
                    color = BmSurfaceAlt,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        val audioSel = audioOnly
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (audioSel) BmEmerald else Color.Transparent)
                                .clickable { if (!audioSel) onToggleAudioVideo() }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                "Chanson",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (audioSel) Color.Black else BmTextSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (!audioSel) BmSky else Color.Transparent)
                                .clickable { if (audioSel) onToggleAudioVideo() }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                "Vidéo",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (!audioSel) Color.Black else BmTextSecondary
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!video.isOffline) {
                    Box {
                        TextButton(onClick = { showQualityMenu = true }) {
                            Icon(
                                imageVector = if (audioOnly) Icons.Rounded.Headphones else Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = if (audioOnly) BmEmerald else BmSky,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (audioOnly) "Audio" else selectedQualityLabel,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        DropdownMenu(
                            expanded = showQualityMenu,
                            onDismissRequest = { showQualityMenu = false },
                            modifier = Modifier.background(BmSurface)
                        ) {
                            val opts = stream?.videoOptions.orEmpty()
                            opts.forEach { opt ->
                                val isSel = !audioOnly && selectedQualityLabel == "${opt.height}p"
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            opt.label,
                                            color = if (isSel) BmEmerald else Color.White,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        showQualityMenu = false
                                        onSelectQuality("${opt.height}p", opt)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Audio seul",
                                        color = if (audioOnly) BmEmerald else Color.White,
                                        fontWeight = if (audioOnly) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    showQualityMenu = false
                                    onSelectQuality("Audio seul", null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Auto", color = Color.White) },
                                onClick = {
                                    showQualityMenu = false
                                    onSelectQuality("Auto", opts.firstOrNull { !it.needsMerge } ?: opts.firstOrNull())
                                }
                            )
                        }
                    }

                    IconButton(onClick = { showDownloadSheet = true }) {
                        if (isDownloading) {
                            CircularProgressIndicator(color = BmEmerald, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = "Télécharger", tint = Color.White)
                        }
                    }
                }
            }
        }

        // Zone média 16:9 (vidéo ou pochette audio)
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
            } else if (audioOnly || (video.isOffline && !video.isVideoOffline)) {
                val thumb = stream?.thumbnailUrl?.ifBlank { video.thumbnailUrl } ?: video.thumbnailUrl
                if (thumb.isNotBlank()) {
                    AsyncImage(
                        model = thumb,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.28f
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = BmEmerald,
                        modifier = Modifier.size(46.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (video.isOffline) "Lecture hors-ligne" else "Mode audio seul",
                        color = BmEmerald,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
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

        // Contrôles musique complets : Aléatoire | Précédent | Lecture/Pause | Suivant | Répéter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Aléatoire",
                    tint = if (shuffleEnabled) BmEmerald else BmTextSecondary
                )
            }
            IconButton(onClick = onPrevious, enabled = canPrevious) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Précédent",
                    tint = if (canPrevious) Color.White else BmTextSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(
                onClick = { if (isPlaying) controller?.pause() else controller?.play() },
                modifier = Modifier
                    .size(56.dp)
                    .background(Color.White, CircleShape)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Lecture / Pause",
                    tint = Color.Black,
                    modifier = Modifier.size(32.dp)
                )
            }
            IconButton(onClick = onNext, enabled = canNext) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Suivant",
                    tint = if (canNext) Color.White else BmTextSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(onClick = onToggleRepeat) {
                Icon(
                    if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Répéter",
                    tint = if (repeatOne) BmEmerald else BmTextSecondary
                )
            }
        }

        // Infos complètes sous la vidéo + actions + À suivre
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stream?.title?.ifBlank { video.title } ?: video.title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val avatarUrl = stream?.uploaderAvatarUrl?.ifBlank { video.uploaderAvatarUrl } ?: video.uploaderAvatarUrl
                    if (avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = null,
                            modifier = Modifier.size(34.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(34.dp).background(BmSurfaceAlt, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = BmTextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stream?.channelName?.ifBlank { video.channelName } ?: video.channelName.ifBlank { "Chaîne" },
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            stream?.viewsText?.ifBlank { video.viewsText }?.takeIf { it.isNotBlank() },
                            stream?.uploadDateText?.ifBlank { video.uploadDateText }?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(meta, color = BmTextSecondary, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    FilterChip(
                        selected = isSubscribed,
                        onClick = onToggleSubscribe,
                        label = { Text(if (isSubscribed) "Abonné" else "S'abonner", fontSize = 11.sp) }
                    )
                }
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
                    if (!video.isOffline) {
                        item {
                            AssistChip(
                                onClick = { showDownloadSheet = true },
                                label = { Text("Télécharger", fontSize = 11.sp) },
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, tint = BmSky, modifier = Modifier.size(15.dp)) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = onAddToPlaylist,
                                label = { Text("Playlist", fontSize = 11.sp) },
                                leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp)) }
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
                        AssistChip(
                            onClick = onCycleSleepTimer,
                            label = { Text(if (sleepMinutesRemaining > 0) "Veille ${sleepMinutesRemaining}m" else "Minuteur", fontSize = 11.sp) },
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
                            val sub = listOfNotNull(
                                item.channelName.takeIf { it.isNotBlank() },
                                item.viewsText.takeIf { it.isNotBlank() },
                                item.uploadDateText.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            Text(
                                text = sub,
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

    // Panneau complet de téléchargement façon YMusic (Audio M4A/MP3 + Vidéo HD + Sous-titres)
    if (showDownloadSheet && stream != null) {
        ModalBottomSheet(
            onDismissRequest = { showDownloadSheet = false },
            containerColor = BmSurface
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = stream.title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = BmEmerald)
                        Text("AUDIO", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                items(stream.audioOptions) { opt ->
                    Surface(
                        color = BmSurfaceAlt,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showDownloadSheet = false
                                onDownloadAudioOption(opt)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(opt.format.uppercase(), color = BmTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${opt.bitrateKbps} kbps" + if (opt.needsMp3Transcode) " • Conversion" else "",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(StreamRepository.formatSize(opt.estimatedSizeBytes), color = BmEmerald, fontSize = 12.sp)
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = BmSky)
                        Text("VIDÉO", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                items(stream.videoOptions) { opt ->
                    Surface(
                        color = BmSurfaceAlt,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showDownloadSheet = false
                                onDownloadVideoOption(opt)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(opt.format.uppercase(), color = BmTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                opt.label + if (opt.needsMerge) " • Audio inclus" else "",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(StreamRepository.formatSize(opt.estimatedSizeBytes), color = BmSky, fontSize = 12.sp)
                        }
                    }
                }

                if (stream.subtitleOptions.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = Color.White)
                            Text("SOUS-TITRES", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(stream.subtitleOptions) { sub ->
                                AssistChip(
                                    onClick = {
                                        showDownloadSheet = false
                                        onDownloadSubtitleOption(sub)
                                    },
                                    label = { Text(sub.displayName, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
