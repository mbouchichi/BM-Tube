package com.bmtube.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
import kotlinx.coroutines.delay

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
    val accent = MaterialTheme.colorScheme.primary
    var showQualityMenu by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var sheetTab by remember { mutableStateOf(0) } // 0 = À suivre, 1 = Infos, 2 = Similaires

    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableStateOf(0f) }

    LaunchedEffect(controller, video.id, isPlaying) {
        while (true) {
            if (controller != null && !isSeeking) {
                positionMs = controller.currentPosition.coerceAtLeast(0L)
                val d = controller.duration
                durationMs = if (d > 0L) d else (stream?.durationSec ?: video.durationSec) * 1000L
            }
            delay(450L)
        }
    }

    val thumbUrl = stream?.thumbnailUrl?.ifBlank { video.thumbnailUrl } ?: video.thumbnailUrl
    val titleText = stream?.title?.ifBlank { video.title } ?: video.title
    val channelName = stream?.channelName?.ifBlank { video.channelName } ?: video.channelName.ifBlank { "Hors-ligne" }
    val viewsText = stream?.viewsText?.ifBlank { video.viewsText } ?: video.viewsText
    val dateText = stream?.uploadDateText?.ifBlank { video.uploadDateText } ?: video.uploadDateText

    val gradientBg = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF332028),
            Color(0xFF1A1216),
            Color(0xFF0A0A0C)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(gradientBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Barre supérieure façon YouTube Music : Réduire | Titre / Vidéo | Résolution + Télécharger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onMinimize) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Réduire",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                if (!video.isOffline) {
                    Surface(
                        color = Color(0xFF1F1F23).copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(1.dp, BmPillBorder, RoundedCornerShape(999.dp))
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (audioOnly) Color(0xFF3B3B40) else Color.Transparent)
                                    .clickable { if (!audioOnly) onToggleAudioVideo() }
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    "Titre",
                                    fontSize = 12.sp,
                                    fontWeight = if (audioOnly) FontWeight.Bold else FontWeight.Medium,
                                    color = if (audioOnly) Color.White else BmTextSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (!audioOnly) Color(0xFF3B3B40) else Color.Transparent)
                                    .clickable { if (audioOnly) onToggleAudioVideo() }
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    "Vidéo",
                                    fontSize = 12.sp,
                                    fontWeight = if (!audioOnly) FontWeight.Bold else FontWeight.Medium,
                                    color = if (!audioOnly) Color.White else BmTextSecondary
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        if (video.isVideoOffline) "Vidéo hors-ligne" else "Audio hors-ligne",
                        color = BmTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (!video.isOffline) {
                    Box {
                        IconButton(onClick = { showQualityMenu = true }) {
                            Icon(
                                Icons.Rounded.HighQuality,
                                contentDescription = "Qualité",
                                tint = if (audioOnly) BmTextSecondary else Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showQualityMenu,
                            onDismissRequest = { showQualityMenu = false },
                            modifier = Modifier.background(Color(0xFF212124))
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
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Zone média : Grande pochette carrée façon YT Music (mode Titre) OU lecteur vidéo 16:9 (mode Vidéo)
            if (isLoadingStream) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
                }
            } else if (playerError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = playerError,
                            color = Color.White,
                            fontSize = 13.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White)
                        ) {
                            Text("Réessayer", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (audioOnly || (video.isOffline && !video.isVideoOffline)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .aspectRatio(1f)
                            .shadow(24.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1F1F24)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumbUrl.isNotBlank()) {
                            AsyncImage(
                                model = thumbUrl,
                                contentDescription = titleText,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = BmTextSecondary,
                                modifier = Modifier.size(84.dp)
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                    ) {
                        if (controller != null) {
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
                        if (!video.isOffline) {
                            IconButton(
                                onClick = onEnterPip,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(34.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = "Mini-fenêtre",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Titre + Artiste + Boutons rapides
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = channelName,
                        color = BmTextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleLike) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                        contentDescription = "J'aime",
                        tint = if (isLiked) Color.White else BmTextSecondary
                    )
                }
                if (!video.isOffline) {
                    IconButton(onClick = { showDownloadSheet = true }) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Rounded.Download,
                                contentDescription = "Télécharger",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Barre de progression interactive YouTube Music
            val sliderValue = if (isSeeking) {
                seekFraction
            } else if (durationMs > 0L) {
                (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f

            Slider(
                value = sliderValue,
                onValueChange = { f ->
                    isSeeking = true
                    seekFraction = f
                },
                onValueChangeFinished = {
                    if (durationMs > 0L) {
                        val target = (seekFraction * durationMs).toLong()
                        controller?.seekTo(target)
                        positionMs = target
                    }
                    isSeeking = false
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color(0x44FFFFFF)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val shownPos = if (isSeeking && durationMs > 0L) (seekFraction * durationMs).toLong() else positionMs
                Text(
                    StreamRepository.formatDuration(shownPos / 1000L).ifBlank { "0:00" },
                    color = BmTextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    StreamRepository.formatDuration(durationMs / 1000L).ifBlank { "0:00" },
                    color = BmTextSecondary,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Contrôles transport signature YouTube Music
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Aléatoire",
                        tint = if (shuffleEnabled) accent else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = onPrevious, enabled = canPrevious) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        contentDescription = "Précédent",
                        tint = if (canPrevious) Color.White else Color.White.copy(alpha = 0.3f),
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(
                    onClick = { if (isPlaying) controller?.pause() else controller?.play() },
                    modifier = Modifier
                        .size(68.dp)
                        .background(Color.White, CircleShape)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Lecture / Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(38.dp)
                    )
                }
                IconButton(onClick = onNext, enabled = canNext) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = "Suivant",
                        tint = if (canNext) Color.White else Color.White.copy(alpha = 0.3f),
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(onClick = onToggleRepeat) {
                    Icon(
                        if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Répéter",
                        tint = if (repeatOne) accent else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Rangée d'actions secondaires discrètes
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!video.isOffline) {
                    item {
                        ActionPill(
                            icon = Icons.Rounded.PlaylistAdd,
                            label = "Enregistrer",
                            onClick = onAddToPlaylist
                        )
                    }
                    item {
                        ActionPill(
                            icon = Icons.Rounded.PersonAdd,
                            label = if (isSubscribed) "Abonné" else "S'abonner",
                            highlighted = isSubscribed,
                            onClick = onToggleSubscribe
                        )
                    }
                }
                item {
                    ActionPill(
                        icon = Icons.Rounded.Speed,
                        label = "${playbackSpeed}×",
                        onClick = onCycleSpeed
                    )
                }
                item {
                    ActionPill(
                        icon = Icons.Rounded.Bedtime,
                        label = if (sleepMinutesRemaining > 0) "${sleepMinutesRemaining} min" else "Veille",
                        highlighted = sleepMinutesRemaining > 0,
                        onClick = onCycleSleepTimer
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Les 3 onglets signature en bas de YouTube Music
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("À SUIVRE", "INFOS", "SIMILAIRES").forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        color = if (sheetTab == idx && showQueueSheet) Color.White else Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                sheetTab = idx
                                showQueueSheet = true
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    // Feuille bas de page : À SUIVRE / INFOS / SIMILAIRES
    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = Color(0xFF1A1A1D),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.72f)
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("À SUIVRE", "INFOS", "SIMILAIRES").forEachIndexed { idx, label ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { sheetTab = idx }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (sheetTab == idx) Color.White else BmTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(2.dp)
                                    .background(if (sheetTab == idx) Color.White else Color.Transparent)
                            )
                        }
                    }
                }
                HorizontalDivider(color = BmDivider)
                Spacer(modifier = Modifier.height(10.dp))

                when (sheetTab) {
                    0 -> {
                        if (relatedVideos.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Aucun titre suivant pour le moment.", color = BmTextSecondary, fontSize = 13.sp)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(relatedVideos, key = { it.id }) { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                showQueueSheet = false
                                                onPlayRelated(item)
                                            }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = item.thumbnailUrl,
                                            contentDescription = item.title,
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(BmSurfaceAlt),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                item.title,
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val meta = listOfNotNull(
                                                item.channelName.takeIf { it.isNotBlank() },
                                                StreamRepository.formatDuration(item.durationSec).takeIf { it.isNotBlank() }
                                            ).joinToString(" • ")
                                            Text(
                                                meta,
                                                color = BmTextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = BmTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val avatarUrl = stream?.uploaderAvatarUrl?.ifBlank { video.uploaderAvatarUrl } ?: video.uploaderAvatarUrl
                                    if (avatarUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = avatarUrl,
                                            contentDescription = null,
                                            modifier = Modifier.size(44.dp).clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.size(44.dp).background(BmSurfaceAlt, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Person, contentDescription = null, tint = BmTextSecondary)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(channelName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        val meta = listOfNotNull(
                                            viewsText.takeIf { it.isNotBlank() },
                                            dateText.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ")
                                        if (meta.isNotBlank()) {
                                            Text(meta, color = BmTextSecondary, fontSize = 12.sp)
                                        }
                                    }
                                    Button(
                                        onClick = onToggleSubscribe,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSubscribed) BmSurfaceAlt else Color.White
                                        ),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            if (isSubscribed) "Abonné" else "S'abonner",
                                            color = if (isSubscribed) Color.White else Color.Black,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            item {
                                Surface(
                                    color = BmSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("Détails du média", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Titre : $titleText", color = BmTextSecondary, fontSize = 12.sp)
                                        Text("Chaîne : $channelName", color = BmTextSecondary, fontSize = 12.sp)
                                        if (viewsText.isNotBlank()) Text("Vues : $viewsText", color = BmTextSecondary, fontSize = 12.sp)
                                        if (dateText.isNotBlank()) Text("Publié : $dateText", color = BmTextSecondary, fontSize = 12.sp)
                                        Text(
                                            "Qualité actuelle : ${if (audioOnly) "Audio seul" else selectedQualityLabel}",
                                            color = BmEmerald,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                            if (!video.isOffline) {
                                item {
                                    Button(
                                        onClick = {
                                            showQueueSheet = false
                                            showDownloadSheet = true
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.Black)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Télécharger (MP3 / M4A / MP4 HD)", color = Color.Black, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(relatedVideos, key = { it.id }) { item ->
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            showQueueSheet = false
                                            onPlayRelated(item)
                                        }
                                ) {
                                    AsyncImage(
                                        model = item.thumbnailUrl,
                                        contentDescription = item.title,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BmSurfaceAlt),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        item.title,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        item.channelName,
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
    }

    // Feuille complète de téléchargement (Audio M4A/MP3, Vidéo HD MP4, Sous-titres)
    if (showDownloadSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDownloadSheet = false },
            containerColor = Color(0xFF1E1E22),
            contentColor = Color.White
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (thumbUrl.isNotBlank()) {
                            AsyncImage(
                                model = thumbUrl,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(titleText, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(channelName, color = BmTextSecondary, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = BmDivider)
                }

                item {
                    Text(
                        "TÉLÉCHARGER EN AUDIO",
                        color = BmEmerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }

                val audioOpts = stream?.audioOptions.orEmpty()
                if (audioOpts.isEmpty()) {
                    item {
                        Text("Flux audio en cours de chargement…", color = BmTextSecondary, fontSize = 12.sp)
                    }
                } else {
                    items(audioOpts) { opt ->
                        DownloadOptionRow(
                            icon = Icons.Rounded.Audiotrack,
                            iconTint = BmEmerald,
                            label = opt.label,
                            subLabel = if (opt.needsMp3Transcode) "Conversion MP3" else "Flux natif",
                            sizeBytes = opt.estimatedSizeBytes
                        ) {
                            showDownloadSheet = false
                            onDownloadAudioOption(opt)
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "TÉLÉCHARGER EN VIDÉO",
                        color = BmSky,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }

                val videoOpts = stream?.videoOptions.orEmpty()
                if (videoOpts.isEmpty()) {
                    item {
                        Text("Aucun flux vidéo disponible.", color = BmTextSecondary, fontSize = 12.sp)
                    }
                } else {
                    items(videoOpts) { opt ->
                        DownloadOptionRow(
                            icon = Icons.Rounded.Videocam,
                            iconTint = BmSky,
                            label = opt.label,
                            subLabel = if (opt.needsMerge) "Fusion Audio + Vidéo HD" else "MP4 direct",
                            sizeBytes = opt.estimatedSizeBytes
                        ) {
                            showDownloadSheet = false
                            onDownloadVideoOption(opt)
                        }
                    }
                }

                val subOpts = stream?.subtitleOptions.orEmpty()
                if (subOpts.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "SOUS-TITRES",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    items(subOpts) { sub ->
                        Surface(
                            color = BmSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showDownloadSheet = false
                                    onDownloadSubtitleOption(sub)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(sub.displayName, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text(".${sub.formatExt}", color = BmTextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        color = if (highlighted) Color(0x33FFFFFF) else BmPillBg,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .border(1.dp, BmPillBorder, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun DownloadOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    subLabel: String,
    sizeBytes: Long,
    onClick: () -> Unit
) {
    Surface(
        color = BmSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(subLabel, color = BmTextSecondary, fontSize = 11.sp)
            }
            val sizeText = if (sizeBytes > 0L) String.format("%.1f Mo", sizeBytes / (1024f * 1024f)) else "--"
            Text(sizeText, color = BmTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}
