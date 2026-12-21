package com.bmtube.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.bmtube.app.BuildConfig
import com.bmtube.app.R
import com.bmtube.app.data.*
import com.bmtube.app.playback.PlaybackService
import com.bmtube.app.ui.theme.*
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class BmTab(val label: String) {
    HOME("Accueil"),
    SUBS("Abonnements"),
    OFFLINE("Bibliothèque"),
    YOU("Vous")
}

private val HOME_CHIPS = listOf(
    "Pour toi", "Podcasts", "Énergie", "Bonne humeur", "Détente",
    "Sport", "Pour la route", "Fête", "Concentration", "Romance",
    "Triste", "Sommeil", "Concerts", "Tendances Maroc"
)
private val SPEED_STEPS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

@Composable
fun BMTubeApp(
    inPipMode: Boolean,
    amoledMode: Boolean,
    accentKey: String,
    sharedUrl: String? = null,
    onSharedUrlConsumed: () -> Unit = {},
    onThemeChanged: (Boolean, String) -> Unit,
    onControllerReady: (MediaController?) -> Unit,
    onBgPlayChanged: (Boolean) -> Unit,
    onAudioOnlyChanged: (Boolean) -> Unit,
    onEnterPip: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val store = remember { LocalStore(context) }

    val bg = MaterialTheme.colorScheme.background
    val accent = MaterialTheme.colorScheme.primary

    var activeTab by remember { mutableStateOf(BmTab.HOME) }
    var activeChip by remember { mutableStateOf("Pour toi") }
    var libSubTab by remember { mutableStateOf(0) } // 0 = Playlists, 1 = Hors-ligne

    var audioOnly by remember { mutableStateOf(store.isAudioOnly()) }
    var bgPlay by remember { mutableStateOf(store.isBackgroundPlayEnabled()) }
    var wifiOnlyDl by remember { mutableStateOf(store.isWifiOnlyDownload()) }
    var subscriptions by remember { mutableStateOf(store.getSubscriptions()) }
    var likes by remember { mutableStateOf(store.getLikes()) }
    var playlists by remember { mutableStateOf(store.getPlaylists()) }
    var resumeEntries by remember { mutableStateOf(store.getResumeEntries()) }
    var offlineTracks by remember { mutableStateOf(MediaProcessor.listAllOfflineMedia(context)) }

    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf(store.getLastSearch()) }
    var feedVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var feedLoading by remember { mutableStateOf(false) }
    var feedError by remember { mutableStateOf<String?>(null) }

    var selectedChannel by remember { mutableStateOf<ChannelSubscription?>(null) }
    var channelVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var channelLoading by remember { mutableStateOf(false) }

    var selectedPlaylist by remember { mutableStateOf<LocalPlaylist?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    var currentVideo by remember { mutableStateOf<VideoItem?>(null) }
    var currentStream by remember { mutableStateOf<ResolvedStream?>(null) }
    var watchOpen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var repeatOne by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var selectedQualityLabel by remember { mutableStateOf("Auto") }
    var isDownloading by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableStateOf(1f) }
    var streamLoading by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var relatedVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var playbackQueue by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var playHistory by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var sleepMinutes by remember { mutableStateOf(0) }
    var updateStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(bgPlay) { onBgPlayChanged(bgPlay) }
    LaunchedEffect(audioOnly) { onAudioOnlyChanged(audioOnly) }

    var controller by remember { mutableStateOf<MediaController?>(null) }
    DisposableEffect(context) {
        var future: ListenableFuture<MediaController>? = null
        runCatching {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            future = MediaController.Builder(context, token).buildAsync()
            future?.addListener({
                val ctrl = runCatching { future?.get() }.getOrNull()
                controller = ctrl
                onControllerReady(ctrl)
            }, MoreExecutors.directExecutor())
        }
        onDispose {
            future?.let { MediaController.releaseFuture(it) }
            onControllerReady(null)
        }
    }

    fun startMediaUri(uri: String, title: String, artist: String, thumbUrl: String, startPosMs: Long = 0L) {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
        if (thumbUrl.isNotBlank()) {
            runCatching { metaBuilder.setArtworkUri(Uri.parse(thumbUrl)) }
        }
        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setMediaMetadata(metaBuilder.build())
            .build()
        controller?.setMediaItem(mediaItem, startPosMs)
        controller?.setPlaybackSpeed(playbackSpeed)
        controller?.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        controller?.prepare()
        controller?.play()
    }

    fun playVideo(
        item: VideoItem,
        openWatch: Boolean = true,
        resumePosMs: Long = 0L,
        queue: List<VideoItem>? = null,
        pushHistory: Boolean = true
    ) {
        // Sauvegarder la position et l'historique du morceau précédent
        currentVideo?.let { prev ->
            val pos = controller?.currentPosition ?: 0L
            if (pos >= 10_000L && !prev.isOffline) {
                store.saveResumePosition(prev, pos)
                resumeEntries = store.getResumeEntries()
            }
            if (pushHistory && prev.id != item.id) {
                playHistory = (playHistory + prev).takeLast(30)
            }
        }
        if (queue != null) {
            playbackQueue = queue
        }

        currentVideo = item
        watchOpen = openWatch
        playerError = null

        if (item.isOffline && item.localPath.isNotBlank()) {
            currentStream = null
            val qOthers = playbackQueue.filterNot { it.id == item.id }
            relatedVideos = qOthers
            streamLoading = false
            startMediaUri(Uri.fromFile(java.io.File(item.localPath)).toString(), item.title, "Hors-ligne", "", 0L)
            return
        }

        streamLoading = true
        scope.launch {
            StreamRepository.resolveStream(item.url)
                .onSuccess { resolved ->
                    currentStream = resolved
                    relatedVideos = resolved.relatedItems
                    val targetUrl = if (audioOnly) {
                        resolved.audioStreamUrl ?: resolved.videoStreamUrl
                    } else {
                        resolved.videoStreamUrl ?: resolved.audioStreamUrl
                    }
                    if (!targetUrl.isNullOrBlank()) {
                        startMediaUri(targetUrl, resolved.title, resolved.channelName, resolved.thumbnailUrl, resumePosMs)
                    } else {
                        playerError = "Aucun flux disponible pour cette vidéo."
                    }
                }
                .onFailure { err ->
                    playerError = err.localizedMessage?.take(120) ?: "Impossible de lire cette vidéo."
                }
            streamLoading = false
        }
    }

    fun toggleAudioVideoMode() {
        val next = !audioOnly
        audioOnly = next
        store.setAudioOnly(next)

        val resolved = currentStream
        val video = currentVideo
        if (resolved != null && video != null && !video.isOffline) {
            val savedPos = controller?.currentPosition ?: 0L
            val targetUrl = if (next) {
                resolved.audioStreamUrl ?: resolved.videoStreamUrl
            } else {
                resolved.videoStreamUrl ?: resolved.audioStreamUrl
            }
            if (!targetUrl.isNullOrBlank()) {
                playerError = null
                startMediaUri(targetUrl, resolved.title, resolved.channelName, resolved.thumbnailUrl, savedPos)
            }
        }
    }

        fun hasPreviousTrack(): Boolean = playHistory.isNotEmpty() || playbackQueue.size > 1
    fun hasNextTrack(): Boolean = playbackQueue.size > 1 || relatedVideos.isNotEmpty()

    fun playNextTrack(openWatch: Boolean = watchOpen) {
        val cur = currentVideo ?: return
        val qIdx = playbackQueue.indexOfFirst { it.id == cur.id }
        val nextItem = when {
            shuffleEnabled && playbackQueue.size > 1 -> playbackQueue.filterNot { it.id == cur.id }.randomOrNull()
            qIdx >= 0 && playbackQueue.size > 1 -> playbackQueue[(qIdx + 1) % playbackQueue.size]
            relatedVideos.isNotEmpty() -> relatedVideos.first()
            else -> null
        }
        if (nextItem != null) {
            playVideo(nextItem, openWatch = openWatch)
        }
    }

    fun playPreviousTrack(openWatch: Boolean = watchOpen) {
        val pos = controller?.currentPosition ?: 0L
        if (pos > 3_500L) {
            controller?.seekTo(0L)
            return
        }
        val prevFromHistory = playHistory.lastOrNull()
        if (prevFromHistory != null) {
            playHistory = playHistory.dropLast(1)
            playVideo(prevFromHistory, openWatch = openWatch, pushHistory = false)
            return
        }
        val cur = currentVideo ?: return
        val qIdx = playbackQueue.indexOfFirst { it.id == cur.id }
        if (qIdx >= 0 && playbackQueue.size > 1) {
            val prevIdx = if (qIdx == 0) playbackQueue.lastIndex else qIdx - 1
            playVideo(playbackQueue[prevIdx], openWatch = openWatch, pushHistory = false)
        } else {
            controller?.seekTo(0L)
        }
    }

    // Connexion des boutons Précédent / Suivant de l'écran verrouillé et Bluetooth
    DisposableEffect(Unit) {
        PlaybackService.onSkipNext = { playNextTrack(openWatch = watchOpen) }
        PlaybackService.onSkipPrevious = { playPreviousTrack(openWatch = watchOpen) }
        PlaybackService.hasNextAvailable = { hasNextTrack() }
        PlaybackService.hasPreviousAvailable = { hasPreviousTrack() }
        onDispose {
            PlaybackService.onSkipNext = null
            PlaybackService.onSkipPrevious = null
        }
    }

    // Lecture automatique d'un lien partagé depuis YouTube
    LaunchedEffect(sharedUrl) {
        val url = sharedUrl
        if (!url.isNullOrBlank()) {
            onSharedUrlConsumed()
            val id = url.substringAfter("v=").substringBefore("&").ifBlank { url.hashCode().toString() }
            playVideo(VideoItem(id = id, title = "Chargement du lien partagé…", channelName = "", url = url), openWatch = true)
        }
    }

    // Sauvegarde périodique de la position pour "Reprendre la lecture"
    LaunchedEffect(currentVideo, isPlaying) {
        while (isPlaying && currentVideo != null && currentVideo?.isOffline == false) {
            delay(15_000L)
            val pos = controller?.currentPosition ?: 0L
            currentVideo?.let {
                if (pos >= 10_000L) {
                    store.saveResumePosition(it, pos)
                    resumeEntries = store.getResumeEntries()
                }
            }
        }
    }

    // Synchronisation écran verrouillé / Bluetooth / fin de vidéo
    DisposableEffect(controller) {
        val ctrl = controller
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED && !repeatOne && hasNextTrack()) {
                    currentVideo?.let { resumeEntries = store.removeResume(it.id) }
                    playNextTrack(openWatch = watchOpen)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = "Lecture interrompue. Vérifie ta connexion ou réessaie."
                isPlaying = false
            }
        }
        ctrl?.addListener(listener)
        if (ctrl != null) isPlaying = ctrl.isPlaying
        onDispose { ctrl?.removeListener(listener) }
    }

    // Minuteur de veille
    LaunchedEffect(sleepMinutes) {
        if (sleepMinutes > 0) {
            delay(60_000L)
            sleepMinutes -= 1
            if (sleepMinutes == 0) {
                controller?.pause()
                Toast.makeText(context, "Minuteur terminé : lecture en pause", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun loadChip(chip: String) {
        activeChip = chip
        feedLoading = true
        feedError = null
        scope.launch {
            val result = if (chip == "Pour toi") {
                StreamRepository.searchVideos(store.getLastSearch().ifBlank { "musique marocaine et internationale 2026" })
            } else {
                StreamRepository.fetchMoodFeed(chip)
            }
            result
                .onSuccess { feedVideos = it }
                .onFailure { feedError = "Impossible de charger ce fil pour le moment." }
            feedLoading = false
        }
    }

    fun performSearch(raw: String) {
        val term = raw.trim().ifEmpty { "musique calme focus" }
        store.setLastSearch(term)
        activeChip = "Pour toi"
        feedLoading = true
        feedError = null
        scope.launch {
            StreamRepository.searchVideos(term)
                .onSuccess { feedVideos = it }
                .onFailure { feedError = "Impossible de charger les vidéos." }
            feedLoading = false
        }
    }

    fun loadChannel(sub: ChannelSubscription) {
        selectedChannel = sub
        if (sub.url.isBlank()) {
            channelVideos = emptyList()
            return
        }
        channelLoading = true
        scope.launch {
            StreamRepository.fetchChannelVideos(sub.url)
                .onSuccess { channelVideos = it }
                .onFailure { channelVideos = emptyList() }
            channelLoading = false
        }
    }

    LaunchedEffect(Unit) { loadChip("Pour toi") }

    BackHandler(enabled = watchOpen || selectedChannel != null || selectedPlaylist != null) {
        when {
            watchOpen -> watchOpen = false
            selectedChannel != null -> selectedChannel = null
            selectedPlaylist != null -> selectedPlaylist = null
        }
    }

    if (inPipMode && currentVideo != null) {
        WatchPlayerScreen(
            video = currentVideo!!,
            stream = currentStream,
            controller = controller,
            audioOnly = false,
            selectedQualityLabel = selectedQualityLabel,
            isPlaying = isPlaying,
            isLoadingStream = streamLoading,
            isDownloading = isDownloading,
            playerError = playerError,
            isLiked = false,
            isSubscribed = false,
            shuffleEnabled = shuffleEnabled,
            repeatOne = repeatOne,
            playbackSpeed = playbackSpeed,
            sleepMinutesRemaining = 0,
            relatedVideos = emptyList(),
            onMinimize = {},
            onRetry = { playVideo(currentVideo!!) },
            onToggleAudioVideo = {},
            onSelectQuality = { _, _ -> },
            onToggleLike = {},
            onToggleSubscribe = {},
            onToggleShuffle = {},
            onToggleRepeat = {},
            onCycleSpeed = {},
            onAddToPlaylist = {},
            onDownloadAudioOption = {},
            onDownloadVideoOption = {},
            onDownloadSubtitleOption = {},
            onCycleSleepTimer = {},
            onEnterPip = {},
            onPlayRelated = {}
        )
        return
    }

    Scaffold(
        containerColor = bg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!searchVisible) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_bm_logo),
                            contentDescription = "BM-Tube",
                            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("BM-Tube", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = BmTextPrimary)
                    }
                } else {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Rechercher...", color = BmTextSecondary, fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(50),
                        trailingIcon = {
                            IconButton(onClick = {
                                performSearch(searchQuery)
                                activeTab = BmTab.HOME
                                watchOpen = false
                            }) {
                                Icon(Icons.Rounded.Search, contentDescription = "Chercher", tint = BmTextPrimary)
                            }
                        }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { toggleAudioVideoMode() }) {
                        Icon(
                            imageVector = if (audioOnly) Icons.Rounded.Headphones else Icons.Rounded.Videocam,
                            contentDescription = if (audioOnly) "Mode audio seul actif" else "Mode vidéo actif",
                            tint = if (audioOnly) BmEmerald else BmSky
                        )
                    }
                    IconButton(onClick = { searchVisible = !searchVisible }) {
                        Icon(
                            imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Recherche",
                            tint = BmTextPrimary
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.background(bg)) {
                if (currentVideo != null && !watchOpen) {
                    val v = currentVideo!!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .background(Color(0xFF1E1E22))
                            .clickable { watchOpen = true }
                            .padding(end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (v.thumbnailUrl.isNotBlank()) {
                            AsyncImage(
                                model = v.thumbnailUrl,
                                contentDescription = v.title,
                                modifier = Modifier.width(96.dp).fillMaxHeight().background(Color.Black),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier.width(68.dp).fillMaxHeight().background(BmSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = BmEmerald)
                            }
                        }

                        Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(v.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(v.channelName.ifBlank { "Hors-ligne" }, color = BmTextSecondary, fontSize = 11.sp, maxLines = 1)
                        }

                        IconButton(onClick = { playPreviousTrack(openWatch = false) }, enabled = hasPreviousTrack()) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Précédent",
                                tint = if (hasPreviousTrack()) Color.White else BmTextSecondary.copy(alpha = 0.45f)
                            )
                        }
                        IconButton(onClick = { if (isPlaying) controller?.pause() else controller?.play() }) {
                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Lecture / Pause", tint = Color.White)
                        }
                        IconButton(onClick = { playNextTrack(openWatch = false) }, enabled = hasNextTrack()) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Suivant",
                                tint = if (hasNextTrack()) Color.White else BmTextSecondary.copy(alpha = 0.45f)
                            )
                        }
                        IconButton(onClick = {
                            controller?.stop()
                            currentVideo = null
                            currentStream = null
                            isPlaying = false
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = BmTextSecondary)
                        }
                    }
                }

                NavigationBar(containerColor = bg, tonalElevation = 0.dp) {
                    BmTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            BmTab.HOME -> Icons.Rounded.Home
                            BmTab.SUBS -> Icons.Rounded.Subscriptions
                            BmTab.OFFLINE -> Icons.Rounded.LibraryMusic
                            BmTab.YOU -> Icons.Rounded.AccountCircle
                        }
                        NavigationBarItem(
                            selected = activeTab == tab,
                            onClick = {
                                activeTab = tab
                                watchOpen = false
                                if (tab == BmTab.OFFLINE) {
                                    offlineTracks = MediaProcessor.listAllOfflineMedia(context)
                                    playlists = store.getPlaylists()
                                }
                            },
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 10.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = accent,
                                selectedTextColor = Color.White,
                                unselectedIconColor = BmTextSecondary,
                                unselectedTextColor = BmTextSecondary,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (watchOpen && currentVideo != null) {
                val v = currentVideo!!
                val chName = currentStream?.channelName?.ifBlank { v.channelName } ?: v.channelName
                val chUrl = currentStream?.channelUrl?.ifBlank { v.channelUrl } ?: v.channelUrl
                WatchPlayerScreen(
                    video = v,
                    stream = currentStream,
                    controller = controller,
                    audioOnly = audioOnly,
                    selectedQualityLabel = selectedQualityLabel,
                    isPlaying = isPlaying,
                    isLoadingStream = streamLoading,
                    isDownloading = isDownloading,
                    playerError = playerError,
                    isLiked = likes.contains(v.id),
                    isSubscribed = subscriptions.any { it.name.equals(chName, ignoreCase = true) },
                    shuffleEnabled = shuffleEnabled,
                    repeatOne = repeatOne,
                    playbackSpeed = playbackSpeed,
                    sleepMinutesRemaining = sleepMinutes,
                    relatedVideos = relatedVideos,
                    onMinimize = { watchOpen = false },
                    onRetry = { playVideo(v, openWatch = true) },
                    onToggleAudioVideo = { toggleAudioVideoMode() },
                    onSelectQuality = { label, opt ->
                        val savedPos = controller?.currentPosition ?: 0L
                        if (opt == null && label == "Audio seul") {
                            audioOnly = true
                            store.setAudioOnly(true)
                            currentStream?.let { st ->
                                val aUrl = st.audioStreamUrl ?: st.videoStreamUrl
                                if (!aUrl.isNullOrBlank()) startMediaUri(aUrl, st.title, st.channelName, st.thumbnailUrl, savedPos)
                            }
                        } else if (opt != null) {
                            audioOnly = false
                            store.setAudioOnly(false)
                            selectedQualityLabel = label
                            currentStream?.let { st ->
                                startMediaUri(opt.videoUrl, st.title, st.channelName, st.thumbnailUrl, savedPos)
                            }
                        }
                    },
                    onToggleLike = { likes = store.toggleLike(v.id) },
                    onToggleSubscribe = { subscriptions = store.toggleSubscription(chName, chUrl) },
                    onToggleShuffle = { shuffleEnabled = !shuffleEnabled },
                    onToggleRepeat = {
                        repeatOne = !repeatOne
                        controller?.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                    },
                    onCycleSpeed = {
                        val idx = SPEED_STEPS.indexOf(playbackSpeed)
                        playbackSpeed = SPEED_STEPS[(idx + 1) % SPEED_STEPS.size]
                        controller?.setPlaybackSpeed(playbackSpeed)
                    },
                    onAddToPlaylist = { showAddToPlaylistDialog = true },
                    onDownloadAudioOption = { opt ->
                        isDownloading = true
                        Toast.makeText(context, "Téléchargement ${opt.label} lancé…", Toast.LENGTH_SHORT).show()
                        scope.launch {
                            MediaProcessor.downloadAudioOption(context, v.title, opt)
                                .onSuccess {
                                    offlineTracks = MediaProcessor.listAllOfflineMedia(context)
                                    Toast.makeText(context, "Audio enregistré : ${it.name}", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { Toast.makeText(context, "Échec : ${it.localizedMessage?.take(60)}", Toast.LENGTH_SHORT).show() }
                            isDownloading = false
                        }
                    },
                    onDownloadVideoOption = { opt ->
                        isDownloading = true
                        Toast.makeText(context, "Téléchargement ${opt.label} lancé…", Toast.LENGTH_SHORT).show()
                        scope.launch {
                            MediaProcessor.downloadVideoOption(context, v.title, opt)
                                .onSuccess {
                                    offlineTracks = MediaProcessor.listAllOfflineMedia(context)
                                    Toast.makeText(context, "Vidéo enregistrée : ${it.name}", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { Toast.makeText(context, "Échec : ${it.localizedMessage?.take(60)}", Toast.LENGTH_SHORT).show() }
                            isDownloading = false
                        }
                    },
                    onDownloadSubtitleOption = { sub ->
                        isDownloading = true
                        scope.launch {
                            MediaProcessor.downloadSubtitle(context, v.title, sub)
                                .onSuccess { Toast.makeText(context, "Sous-titres enregistrés (${sub.displayName})", Toast.LENGTH_SHORT).show() }
                                .onFailure { Toast.makeText(context, "Sous-titres indisponibles", Toast.LENGTH_SHORT).show() }
                            isDownloading = false
                        }
                    },
                    onCycleSleepTimer = {
                        sleepMinutes = when (sleepMinutes) {
                            0 -> 15
                            in 1..15 -> 30
                            in 16..30 -> 60
                            else -> 0
                        }
                    },
                    onEnterPip = onEnterPip,
                    onPlayRelated = { next -> playVideo(next, openWatch = true) },
                    canPrevious = hasPreviousTrack(),
                    canNext = hasNextTrack(),
                    onPrevious = { playPreviousTrack(openWatch = true) },
                    onNext = { playNextTrack(openWatch = true) }
                )
            } else {
                when (activeTab) {
                    BmTab.HOME -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            // Puces de filtres rapides
                            item {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(HOME_CHIPS) { chip ->
                                        val selected = chip == activeChip
                                        Surface(
                                            color = if (selected) Color.White else BmSurfaceAlt,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.clickable { loadChip(chip) }
                                        ) {
                                            Text(
                                                text = chip,
                                                color = if (selected) Color.Black else BmTextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Section "Reprendre la lecture" (façon Rembobiner de YMusic)
                            if (resumeEntries.isNotEmpty() && activeChip == "Pour toi") {
                                item {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text("Reprendre la lecture", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            items(resumeEntries.take(6), key = { it.video.id }) { entry ->
                                                Surface(
                                                    color = BmSurface,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .width(172.dp)
                                                        .clickable { playVideo(entry.video, openWatch = true, resumePosMs = entry.positionMs) }
                                                ) {
                                                    Column {
                                                        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                                                            AsyncImage(
                                                                model = entry.video.thumbnailUrl,
                                                                contentDescription = entry.video.title,
                                                                modifier = Modifier.fillMaxSize(),
                                                                contentScale = ContentScale.Crop
                                                            )
                                                            Text(
                                                                text = "À ${StreamRepository.formatDuration(entry.positionMs / 1000)}",
                                                                color = Color.White,
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier
                                                                    .align(Alignment.BottomStart)
                                                                    .padding(4.dp)
                                                                    .background(accent, RoundedCornerShape(4.dp))
                                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = entry.video.title,
                                                            color = Color.White,
                                                            fontSize = 11.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            when {
                                feedLoading -> {
                                    item {
                                        Box(modifier = Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = accent)
                                        }
                                    }
                                }
                                feedError != null -> {
                                    item {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(feedError!!, color = BmTextSecondary, fontSize = 13.sp)
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Button(onClick = { loadChip(activeChip) }, colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                                                Text("Réessayer", color = Color.White)
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    items(feedVideos, key = { it.id }) { item ->
                                        VideoFeedCard(item = item, onClick = { playVideo(item, queue = feedVideos) })
                                    }
                                }
                            }
                        }
                    }

                    BmTab.SUBS -> {
                        if (selectedChannel != null) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { selectedChannel = null }) {
                                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Retour", tint = Color.White)
                                    }
                                    Text(selectedChannel!!.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                                if (channelLoading) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = accent)
                                    }
                                } else if (channelVideos.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("Aucune vidéo trouvée pour cette chaîne.", color = BmTextSecondary, fontSize = 13.sp)
                                    }
                                } else {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        items(channelVideos, key = { it.id }) { item ->
                                            VideoFeedCard(item = item, onClick = { playVideo(item, queue = channelVideos) })
                                        }
                                    }
                                }
                            }
                        } else if (subscriptions.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("Aucun abonnement pour le moment. Appuie sur « S'abonner » sous une vidéo.", color = BmTextSecondary, fontSize = 13.sp)
                            }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(subscriptions, key = { it.name }) { sub ->
                                    Surface(
                                        color = BmSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().clickable { loadChannel(sub) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(sub.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = BmTextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BmTab.OFFLINE -> {
                        if (selectedPlaylist != null) {
                            val pl = playlists.find { it.id == selectedPlaylist!!.id } ?: selectedPlaylist!!
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { selectedPlaylist = null }) {
                                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Retour", tint = Color.White)
                                    }
                                    Text(pl.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                                    IconButton(onClick = {
                                        playlists = store.deletePlaylist(pl.id)
                                        selectedPlaylist = null
                                    }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Supprimer", tint = BmTextSecondary)
                                    }
                                }
                                if (pl.items.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("Playlist vide. Ajoute des vidéos depuis le lecteur.", color = BmTextSecondary, fontSize = 13.sp)
                                    }
                                } else {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                                        items(pl.items, key = { it.id }) { item ->
                                            VideoFeedCard(item = item, onClick = {
                                                relatedVideos = pl.items.filterNot { it.id == item.id }
                                                playVideo(item, queue = pl.items)
                                            })
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                TabRow(selectedTabIndex = libSubTab, containerColor = bg, contentColor = accent) {
                                    Tab(selected = libSubTab == 0, onClick = { libSubTab = 0 }, text = { Text("Playlists (${playlists.size})") })
                                    Tab(selected = libSubTab == 1, onClick = { libSubTab = 1 }, text = { Text("Hors-ligne (${offlineTracks.size})") })
                                }

                                if (libSubTab == 0) {
                                    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        item {
                                            Button(
                                                onClick = { showCreatePlaylistDialog = true },
                                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Nouvelle playlist", color = Color.White)
                                            }
                                        }
                                        items(playlists, key = { it.id }) { pl ->
                                            Surface(
                                                color = BmSurface,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth().clickable { selectedPlaylist = pl }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = accent)
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(pl.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                                        Text("${pl.items.size} vidéo(s)", color = BmTextSecondary, fontSize = 11.sp)
                                                    }
                                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = BmTextSecondary)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (offlineTracks.isEmpty()) {
                                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                            Text("Aucun audio téléchargé. Utilise « Télécharger » dans le lecteur.", color = BmTextSecondary, fontSize = 13.sp)
                                        }
                                    } else {
                                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            items(offlineTracks, key = { it.filePath }) { track ->
                                                Surface(
                                                    color = BmSurface,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth().clickable {
                                                        val offQueue = offlineTracks.map { t -> VideoItem(t.fileName, t.title, if (t.isVideo) "Vidéo hors-ligne" else "Audio hors-ligne", isOffline = true, isVideoOffline = t.isVideo, localPath = t.filePath) }
                                                        playVideo(
                                                            VideoItem(track.fileName, track.title, if (track.isVideo) "Vidéo hors-ligne" else "Audio hors-ligne", isOffline = true, isVideoOffline = track.isVideo, localPath = track.filePath),
                                                            queue = offQueue
                                                        )
                                                    }
                                                ) {
                                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Rounded.Headphones, contentDescription = null, tint = BmEmerald)
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(track.title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            Text("Audio • ${String.format("%.1f Mo", track.sizeBytes / (1024f * 1024f))}", color = BmTextSecondary, fontSize = 11.sp)
                                                        }
                                                        IconButton(onClick = {
                                                            AudioDownloader.deleteTrack(track.filePath)
                                                            offlineTracks = MediaProcessor.listAllOfflineMedia(context)
                                                        }) {
                                                            Icon(Icons.Rounded.Delete, contentDescription = "Supprimer", tint = BmTextSecondary)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BmTab.YOU -> {
                        val notifsOk = NotificationManagerCompat.from(context).areNotificationsEnabled()
                        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                        val batteryOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            pm.isIgnoringBatteryOptimizations(context.packageName)
                        } else true

                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                Text("Mon espace", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text("BM-Tube v${BuildConfig.VERSION_NAME} • privé et sans publicité", fontSize = 12.sp, color = BmTextSecondary)
                            }

                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    StatTile("J'aime", likes.size.toString(), Modifier.weight(1f))
                                    StatTile("Abonnés", subscriptions.size.toString(), Modifier.weight(1f))
                                    StatTile("Playlists", playlists.size.toString(), Modifier.weight(1f))
                                }
                            }

                            // Diagnostic Arrière-plan (façon YMusic)
                            item {
                                Surface(color = BmSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Diagnostic arrière-plan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        DiagnosticLine("Notifications autorisées", notifsOk) {
                                            runCatching {
                                                val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                }
                                                context.startActivity(i)
                                            }
                                        }
                                        DiagnosticLine("Batterie non restreinte", batteryOk) {
                                            runCatching {
                                                val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                    data = Uri.fromParts("package", context.packageName, null)
                                                }
                                                context.startActivity(i)
                                            }
                                        }
                                    }
                                }
                            }

                            item { HorizontalDivider(color = BmSurfaceAlt) }

                            item {
                                SettingRow("Mode audio seul", "Économise la batterie et Internet", audioOnly) {
                                    if (it != audioOnly) toggleAudioVideoMode()
                                }
                            }
                            item {
                                SettingRow("Écoute écran éteint", "Maintient le son quand le téléphone se verrouille", bgPlay) {
                                    bgPlay = it
                                    store.setBackgroundPlayEnabled(it)
                                }
                            }
                            item {
                                SettingRow("Télécharger en Wi-Fi uniquement", "Protège ton forfait mobile", wifiOnlyDl) {
                                    wifiOnlyDl = it
                                    store.setWifiOnlyDownload(it)
                                }
                            }
                            item {
                                SettingRow("Noir AMOLED pur", "Économise la batterie sur écran OLED", amoledMode) {
                                    store.setAmoledMode(it)
                                    onThemeChanged(it, accentKey)
                                }
                            }

                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("Couleur d'accent", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                    listOf("red" to BmRed, "emerald" to BmEmerald, "sky" to BmSky).forEach { (key, col) ->
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                                .clickable {
                                                    store.setAccentKey(key)
                                                    onThemeChanged(amoledMode, key)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (accentKey == key) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            item { HorizontalDivider(color = BmSurfaceAlt) }

                            // Vérification mise à jour GitHub
                            item {
                                Button(
                                    onClick = {
                                        updateStatus = "Vérification en cours..."
                                        scope.launch {
                                            UpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                                                .onSuccess { res ->
                                                    if (res.isNewer) {
                                                        updateStatus = "Nouvelle version v${res.latestVersion} disponible !"
                                                        runCatching {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(res.releaseUrl)))
                                                        }
                                                    } else {
                                                        updateStatus = "Tu utilises déjà la dernière version (v${BuildConfig.VERSION_NAME})."
                                                    }
                                                }
                                                .onFailure {
                                                    updateStatus = "Aucune mise à jour trouvée sur GitHub pour l'instant."
                                                }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Vérifier les mises à jour", color = Color.White)
                                }
                                if (updateStatus != null) {
                                    Text(updateStatus!!, color = BmTextSecondary, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                                }
                            }

                            // Sauvegarde / Restauration locale
                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(store.exportBackupJson()))
                                            Toast.makeText(context, "Sauvegarde copiée !", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Exporter", color = Color.White, fontSize = 12.sp) }
                                    OutlinedButton(
                                        onClick = { showImportDialog = true },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Importer", color = Color.White, fontSize = 12.sp) }
                                }
                            }

                            item {
                                OutlinedButton(
                                    onClick = {
                                        store.clearHistory()
                                        resumeEntries = emptyList()
                                        searchQuery = ""
                                        Toast.makeText(context, "Historique effacé", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Effacer l'historique & reprises", color = BmTextPrimary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog créer playlist
    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = BmSurface,
            title = { Text("Nouvelle playlist", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Ex. Voiture, Sport, Focus...") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    playlists = store.createPlaylist(newPlaylistName)
                    newPlaylistName = ""
                    showCreatePlaylistDialog = false
                }) { Text("Créer", color = accent) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Annuler", color = BmTextSecondary) }
            }
        )
    }

    // Dialog ajouter à une playlist
    if (showAddToPlaylistDialog && currentVideo != null) {
        AlertDialog(
            onDismissRequest = { showAddToPlaylistDialog = false },
            containerColor = BmSurface,
            title = { Text("Ajouter à une playlist", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (playlists.isEmpty()) {
                        Text("Aucune playlist. Crée-en une d'abord dans Bibliothèque.", color = BmTextSecondary, fontSize = 12.sp)
                    } else {
                        playlists.forEach { pl ->
                            Surface(
                                color = BmSurfaceAlt,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    playlists = store.addVideoToPlaylist(pl.id, currentVideo!!)
                                    Toast.makeText(context, "Ajouté à ${pl.name}", Toast.LENGTH_SHORT).show()
                                    showAddToPlaylistDialog = false
                                }
                            ) {
                                Text(pl.name, color = Color.White, modifier = Modifier.padding(12.dp), fontSize = 13.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAddToPlaylistDialog = false
                    showCreatePlaylistDialog = true
                }) { Text("+ Nouvelle", color = accent) }
            },
            dismissButton = {
                TextButton(onClick = { showAddToPlaylistDialog = false }) { Text("Fermer", color = BmTextSecondary) }
            }
        )
    }

    // Dialog importer sauvegarde
    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = BmSurface,
            title = { Text("Importer une sauvegarde", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    placeholder = { Text("Colle ta sauvegarde ici...") },
                    maxLines = 5
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    store.importBackupJson(importText)
                        .onSuccess {
                            subscriptions = store.getSubscriptions()
                            playlists = store.getPlaylists()
                            likes = store.getLikes()
                            Toast.makeText(context, "Sauvegarde restaurée !", Toast.LENGTH_SHORT).show()
                            importText = ""
                            showImportDialog = false
                        }
                        .onFailure {
                            Toast.makeText(context, "Format invalide", Toast.LENGTH_SHORT).show()
                        }
                }) { Text("Restaurer", color = accent) }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Annuler", color = BmTextSecondary) }
            }
        )
    }
}

@Composable
private fun VideoFeedCard(item: VideoItem, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(BmSurface)) {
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
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(2.dp))
            Text(if (item.viewsText.isNotBlank()) "${item.channelName} • ${item.viewsText}" else item.channelName, color = BmTextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = BmSurface, shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(label, color = BmTextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun DiagnosticLine(label: String, ok: Boolean, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onOpenSettings() }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (ok) BmEmerald else Color(0xFFF59E0B),
                modifier = Modifier.size(18.dp)
            )
            Text(label, color = Color.White, fontSize = 13.sp)
        }
        Text(if (ok) "OK" else "Régler ›", color = if (ok) BmEmerald else Color(0xFFFBBF24), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(subtitle, color = BmTextSecondary, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
